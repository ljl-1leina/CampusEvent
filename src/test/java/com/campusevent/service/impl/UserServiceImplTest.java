package com.campusevent.service.impl;

import com.campusevent.common.exception.BizException;
import com.campusevent.mapper.UserMapper;
import com.campusevent.model.dto.UserLoginDTO;
import com.campusevent.model.dto.UserRegisterDTO;
import com.campusevent.model.entity.User;
import com.campusevent.model.vo.LoginVO;
import com.campusevent.model.vo.UserInfoVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 组 1（注册）、组 2（登录）。Mapper 全部 mock，不依赖数据库与 Redis。
 */
@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    @Mock
    private UserMapper userMapper;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private StringRedisTemplate stringRedisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    @InjectMocks
    private UserServiceImpl userService;

    private UserRegisterDTO registerDto() {
        UserRegisterDTO dto = new UserRegisterDTO();
        dto.setPhone("13900001111");
        dto.setPassword("123456");
        return dto;
    }

    private UserLoginDTO loginDto() {
        UserLoginDTO dto = new UserLoginDTO();
        dto.setPhone("13900001111");
        dto.setPassword("123456");
        return dto;
    }

    // ---------------- 组 1：注册 ----------------

    @Test
    @DisplayName("注册：手机号已存在返回 409，且不写入")
    void register_duplicatePhone_conflict() {
        when(userMapper.selectCount(any())).thenReturn(1L);

        BizException ex = assertThrows(BizException.class, () -> userService.register(registerDto()));

        assertEquals(409, ex.getCode());
        assertEquals("手机号已注册", ex.getMessage());
        verify(userMapper, never()).insert(any(User.class));
    }

    @Test
    @DisplayName("注册：先查后插仍撞唯一索引时，同样转 409 而不是 500")
    void register_raceCondition_conflict() {
        when(userMapper.selectCount(any())).thenReturn(0L);
        when(passwordEncoder.encode(anyString())).thenReturn("hashed");
        when(userMapper.insert(any(User.class)))
                .thenThrow(new org.springframework.dao.DuplicateKeyException("uk_phone"));

        BizException ex = assertThrows(BizException.class, () -> userService.register(registerDto()));

        assertEquals(409, ex.getCode());
    }

    @Test
    @DisplayName("注册：成功时昵称按手机号后四位生成，密码以密文入库")
    void register_success() {
        when(userMapper.selectCount(any())).thenReturn(0L);
        when(passwordEncoder.encode("123456")).thenReturn("hashed");
        doAnswer(invocation -> {
            User user = invocation.getArgument(0);
            user.setId(10L);
            return 1;
        }).when(userMapper).insert(any(User.class));

        UserInfoVO vo = userService.register(registerDto());

        assertEquals(10L, vo.getId());
        assertEquals("用户1111", vo.getNickname());
        assertEquals(0, vo.getRole());
        verify(passwordEncoder).encode("123456");
    }

    // ---------------- 组 2：登录 ----------------

    @Test
    @DisplayName("登录：手机号不存在返回 400，提示与密码错误一致")
    void login_userNotFound() {
        when(userMapper.selectOne(any())).thenReturn(null);

        BizException ex = assertThrows(BizException.class, () -> userService.login(loginDto()));

        assertEquals(400, ex.getCode());
        assertEquals("手机号或密码错误", ex.getMessage());
    }

    @Test
    @DisplayName("登录：密码错误返回 400，且不发 token")
    void login_wrongPassword() {
        User user = new User();
        user.setId(10L);
        user.setPhone("13900001111");
        user.setPassword("hashed");
        when(userMapper.selectOne(any())).thenReturn(user);
        when(passwordEncoder.matches("123456", "hashed")).thenReturn(false);

        BizException ex = assertThrows(BizException.class, () -> userService.login(loginDto()));

        assertEquals(400, ex.getCode());
        verify(stringRedisTemplate, never()).opsForValue();
    }

    @Test
    @DisplayName("登录：成功返回 token，并按 30 分钟写入 Redis")
    void login_success() {
        User user = new User();
        user.setId(10L);
        user.setPhone("13900001111");
        user.setNickname("小明");
        user.setPassword("hashed");
        user.setRole(1);
        when(userMapper.selectOne(any())).thenReturn(user);
        when(passwordEncoder.matches("123456", "hashed")).thenReturn(true);
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);

        LoginVO vo = userService.login(loginDto());

        assertNotNull(vo.getToken());
        assertEquals(10L, vo.getUserId());
        assertEquals(1, vo.getRole());
        // 值是 userId:role，拦截器靠它免回表
        verify(valueOperations).set(eq("login:token:" + vo.getToken()), eq("10:1"), eq(Duration.ofMinutes(30)));
    }
}
