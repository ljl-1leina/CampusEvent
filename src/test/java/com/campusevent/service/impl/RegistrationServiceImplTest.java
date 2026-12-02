package com.campusevent.service.impl;

import com.campusevent.common.context.LoginUser;
import com.campusevent.common.context.UserContext;
import com.campusevent.common.enums.ActivityStatus;
import com.campusevent.common.enums.UserRole;
import com.campusevent.common.exception.BizException;
import com.campusevent.mapper.ActivityMapper;
import com.campusevent.mapper.RegistrationMapper;
import com.campusevent.mapper.UserMapper;
import com.campusevent.model.dto.RegistrationCreateDTO;
import com.campusevent.model.entity.Activity;
import com.campusevent.model.entity.Registration;
import com.campusevent.model.entity.User;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 组 4（报名）、组 5（取消）、组 6（重新报名）。
 * 这里能验证「走的是哪种 SQL」，但 createdAt 由数据库默认值生成，单元测试断不到，
 * 那条依赖真实数据库，见交付说明。
 */
@ExtendWith(MockitoExtension.class)
class RegistrationServiceImplTest {

    private static final long USER_ID = 3L;

    private static final long ACTIVITY_ID = 100L;

    @Mock
    private ActivityMapper activityMapper;

    @Mock
    private RegistrationMapper registrationMapper;

    @Mock
    private UserMapper userMapper;

    @InjectMocks
    private RegistrationServiceImpl registrationService;

    @BeforeEach
    void setUp() {
        UserContext.set(new LoginUser(USER_ID, UserRole.USER.getCode(), "token"));
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    private Activity activity(int status, LocalDateTime signStart, LocalDateTime signDeadline) {
        Activity activity = new Activity();
        activity.setId(ACTIVITY_ID);
        activity.setOrganizerId(1L);
        activity.setTitle("校园歌手大赛");
        activity.setStatus(status);
        activity.setSignStartTime(signStart);
        activity.setSignDeadline(signDeadline);
        activity.setStartTime(signDeadline.plusDays(5));
        activity.setEndTime(signDeadline.plusDays(5).plusHours(2));
        return activity;
    }

    private Activity openActivity() {
        return activity(ActivityStatus.PUBLISHED.getCode(),
                LocalDateTime.now().minusDays(1), LocalDateTime.now().plusDays(1));
    }

    private RegistrationCreateDTO dto() {
        RegistrationCreateDTO dto = new RegistrationCreateDTO();
        dto.setRealName("李明");
        dto.setStudentNo("2023010101");
        return dto;
    }

    private User user() {
        User user = new User();
        user.setId(USER_ID);
        user.setPhone("13900001111");
        return user;
    }

    // ---------------- 组 4：报名 ----------------

    @Test
    @DisplayName("报名：活动已下架按不存在处理，返回 404")
    void register_activityOffline_notFound() {
        when(activityMapper.selectById(ACTIVITY_ID)).thenReturn(
                activity(ActivityStatus.OFFLINE.getCode(),
                        LocalDateTime.now().minusDays(1), LocalDateTime.now().plusDays(1)));

        BizException ex = assertThrows(BizException.class,
                () -> registrationService.register(ACTIVITY_ID, dto()));

        assertEquals(404, ex.getCode());
        assertEquals("活动不存在", ex.getMessage());
        verify(registrationMapper, never()).insert(any(Registration.class));
    }

    @Test
    @DisplayName("报名：未到报名开始时间返回 400")
    void register_beforeSignStart() {
        when(activityMapper.selectById(ACTIVITY_ID)).thenReturn(
                activity(ActivityStatus.PUBLISHED.getCode(),
                        LocalDateTime.now().plusHours(1), LocalDateTime.now().plusDays(1)));

        BizException ex = assertThrows(BizException.class,
                () -> registrationService.register(ACTIVITY_ID, dto()));

        assertEquals(400, ex.getCode());
        assertEquals("报名未开始", ex.getMessage());
    }

    @Test
    @DisplayName("报名：已过报名截止时间返回 400")
    void register_afterDeadline() {
        when(activityMapper.selectById(ACTIVITY_ID)).thenReturn(
                activity(ActivityStatus.PUBLISHED.getCode(),
                        LocalDateTime.now().minusDays(2), LocalDateTime.now().minusSeconds(1)));

        BizException ex = assertThrows(BizException.class,
                () -> registrationService.register(ACTIVITY_ID, dto()));

        assertEquals(400, ex.getCode());
        assertEquals("报名已截止", ex.getMessage());
    }

    @Test
    @DisplayName("报名：重复报名由唯一索引拦下，转 409 而不是 500")
    void register_duplicate_conflict() {
        when(activityMapper.selectById(ACTIVITY_ID)).thenReturn(openActivity());
        when(userMapper.selectById(USER_ID)).thenReturn(user());
        when(registrationMapper.insert(any(Registration.class)))
                .thenThrow(new DuplicateKeyException("uk_activity_user"));

        BizException ex = assertThrows(BizException.class,
                () -> registrationService.register(ACTIVITY_ID, dto()));

        assertEquals(409, ex.getCode());
        assertEquals("已报名", ex.getMessage());
    }

    @Test
    @DisplayName("报名：手机号取自登录账号，不信任请求体")
    void register_phoneFromAccount() {
        when(activityMapper.selectById(ACTIVITY_ID)).thenReturn(openActivity());
        when(userMapper.selectById(USER_ID)).thenReturn(user());
        when(registrationMapper.insert(any(Registration.class))).thenReturn(1);

        registrationService.register(ACTIVITY_ID, dto());

        ArgumentCaptor<Registration> captor = ArgumentCaptor.forClass(Registration.class);
        verify(registrationMapper).insert(captor.capture());
        assertEquals("13900001111", captor.getValue().getPhone());
        assertEquals(USER_ID, captor.getValue().getUserId());
    }

    @Test
    @DisplayName("报名：姓名前后补空格导致 trim 后不足 2 字，返回 400")
    void register_paddedShortName_badRequest() {
        when(activityMapper.selectById(ACTIVITY_ID)).thenReturn(openActivity());
        when(userMapper.selectById(USER_ID)).thenReturn(user());
        RegistrationCreateDTO dto = dto();
        dto.setRealName("     李   ");

        BizException ex = assertThrows(BizException.class,
                () -> registrationService.register(ACTIVITY_ID, dto));

        assertEquals(400, ex.getCode());
        assertEquals("真实姓名需为 2-20 个字符", ex.getMessage());
        verify(registrationMapper, never()).insert(any(Registration.class));
    }

    // ---------------- 组 5：取消 ----------------

    @Test
    @DisplayName("取消：从未报名返回 404「报名记录不存在」")
    void cancel_noRegistration_notFound() {
        when(registrationMapper.delete(any())).thenReturn(0);
        when(activityMapper.selectById(ACTIVITY_ID)).thenReturn(openActivity());

        BizException ex = assertThrows(BizException.class,
                () -> registrationService.cancel(ACTIVITY_ID));

        assertEquals(404, ex.getCode());
        assertEquals("报名记录不存在", ex.getMessage());
    }

    @Test
    @DisplayName("取消：活动不存在返回 404「活动不存在」")
    void cancel_activityNotFound() {
        when(registrationMapper.delete(any())).thenReturn(0);
        when(activityMapper.selectById(ACTIVITY_ID)).thenReturn(null);

        BizException ex = assertThrows(BizException.class,
                () -> registrationService.cancel(ACTIVITY_ID));

        assertEquals(404, ex.getCode());
        assertEquals("活动不存在", ex.getMessage());
    }

    @Test
    @DisplayName("取消：走 DELETE 而不是改状态，且不再查活动")
    void cancel_deletesRow() {
        when(registrationMapper.delete(any())).thenReturn(1);

        registrationService.cancel(ACTIVITY_ID);

        // 成功路径只有一条 SQL：删除。没有回查活动，也没有任何 update
        verify(registrationMapper).delete(any());
        verify(activityMapper, never()).selectById(any());
        verify(registrationMapper, never()).updateById(any());
    }

    @Test
    @DisplayName("取消：重复取消时记录已不存在，返回 404")
    void cancel_twice_notFound() {
        when(registrationMapper.delete(any())).thenReturn(0, 0);
        when(activityMapper.selectById(ACTIVITY_ID)).thenReturn(openActivity());

        assertThrows(BizException.class, () -> registrationService.cancel(ACTIVITY_ID));
        BizException ex = assertThrows(BizException.class,
                () -> registrationService.cancel(ACTIVITY_ID));

        assertEquals(404, ex.getCode());
        assertEquals("报名记录不存在", ex.getMessage());
    }

    // ---------------- 组 6：重新报名 ----------------

    @Test
    @DisplayName("重新报名：生成新记录而不是复用旧行")
    void reRegister_insertsNewRow() {
        // 取消（删除成功），再报名（插入）
        when(registrationMapper.delete(any())).thenReturn(1);
        when(activityMapper.selectById(ACTIVITY_ID)).thenReturn(openActivity());
        when(userMapper.selectById(USER_ID)).thenReturn(user());
        when(registrationMapper.insert(any(Registration.class))).thenReturn(1);

        registrationService.cancel(ACTIVITY_ID);
        registrationService.register(ACTIVITY_ID, dto());

        // 自始至终没有 update：重报就是新增一行，报名时间由数据库写入
        verify(registrationMapper, never()).updateById(any());
        verify(registrationMapper).insert(any(Registration.class));
    }
}
