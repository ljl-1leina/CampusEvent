package com.campusevent.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.campusevent.common.constant.Constants;
import com.campusevent.common.context.LoginUser;
import com.campusevent.common.context.UserContext;
import com.campusevent.common.enums.UserRole;
import com.campusevent.common.exception.BizException;
import com.campusevent.mapper.UserMapper;
import com.campusevent.model.dto.UserLoginDTO;
import com.campusevent.model.dto.UserRegisterDTO;
import com.campusevent.model.entity.User;
import com.campusevent.model.vo.LoginVO;
import com.campusevent.model.vo.UserInfoVO;
import com.campusevent.service.UserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserMapper userMapper;

    private final PasswordEncoder passwordEncoder;

    private final StringRedisTemplate stringRedisTemplate;

    @Override
    public UserInfoVO register(UserRegisterDTO dto) {
        Long exists = userMapper.selectCount(
                Wrappers.<User>lambdaQuery().eq(User::getPhone, dto.getPhone()));
        if (exists != null && exists > 0) {
            throw new BizException(409, "手机号已注册");
        }

        User user = new User();
        user.setPhone(dto.getPhone());
        user.setPassword(passwordEncoder.encode(dto.getPassword()));
        user.setNickname(resolveNickname(dto));
        user.setRole(UserRole.USER.getCode());

        try {
            userMapper.insert(user);
        } catch (DuplicateKeyException e) {
            // 并发下先查后插仍可能撞唯一索引，兜底转成同样的业务提示
            throw new BizException(409, "手机号已注册");
        }

        log.info("注册成功: userId={}, phone={}", user.getId(), user.getPhone());
        return toUserInfo(user);
    }

    @Override
    public LoginVO login(UserLoginDTO dto) {
        User user = userMapper.selectOne(
                Wrappers.<User>lambdaQuery().eq(User::getPhone, dto.getPhone()));

        // 手机号不存在与密码错误给同一提示，不暴露账号是否注册
        if (user == null || !passwordEncoder.matches(dto.getPassword(), user.getPassword())) {
            log.warn("登录失败: phone={}", dto.getPhone());
            throw new BizException(400, "手机号或密码错误");
        }

        String token = UUID.randomUUID().toString().replace("-", "");
        LoginUser loginUser = new LoginUser(user.getId(), user.getRole(), token);
        stringRedisTemplate.opsForValue().set(
                Constants.LOGIN_TOKEN_PREFIX + token,
                loginUser.toRedisValue(),
                Duration.ofMinutes(Constants.TOKEN_TTL_MINUTES));

        log.info("登录成功: userId={}, phone={}", user.getId(), user.getPhone());
        return new LoginVO(token, user.getId(), user.getNickname(), user.getRole());
    }

    @Override
    public void logout() {
        Long userId = UserContext.getUserId();
        stringRedisTemplate.delete(Constants.LOGIN_TOKEN_PREFIX + UserContext.getToken());
        log.info("登出成功: userId={}", userId);
    }

    @Override
    public UserInfoVO me() {
        User user = userMapper.selectById(UserContext.getUserId());
        if (user == null) {
            throw new BizException(401, "请先登录");
        }
        return toUserInfo(user);
    }

    private String resolveNickname(UserRegisterDTO dto) {
        if (dto.getNickname() != null && !dto.getNickname().isBlank()) {
            return dto.getNickname().trim();
        }
        return "用户" + dto.getPhone().substring(dto.getPhone().length() - 4);
    }

    private UserInfoVO toUserInfo(User user) {
        return new UserInfoVO(user.getId(), user.getPhone(), user.getNickname(), user.getRole());
    }
}
