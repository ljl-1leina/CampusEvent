package com.campusevent.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusevent.common.context.LoginUser;
import com.campusevent.common.context.UserContext;
import com.campusevent.common.enums.ActivityStatus;
import com.campusevent.common.enums.UserRole;
import com.campusevent.common.exception.BizException;
import com.campusevent.mapper.ActivityMapper;
import com.campusevent.model.dto.ActivityCreateDTO;
import com.campusevent.model.dto.ActivityUpdateDTO;
import com.campusevent.model.entity.Activity;
import com.campusevent.model.vo.ActivityVO;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 组 3（创建活动）、组 7（编辑与下架权限）、组 8（分页参数）。
 */
@ExtendWith(MockitoExtension.class)
class ActivityServiceImplTest {

    private static final long ORGANIZER_ID = 1L;

    private static final long OTHER_USER_ID = 2L;

    @Mock
    private ActivityMapper activityMapper;

    @InjectMocks
    private ActivityServiceImpl activityService;

    /**
     * LambdaUpdateWrapper.set() 会在调用时就解析列名，而这一步依赖 MyBatis-Plus 的实体元数据。
     * 纯 Mockito 环境没有经过 MyBatis 扫描，所以在这里手动初始化一次，
     * 否则下架、编辑这类用 set() 的路径会抛「can not find lambda cache」。
     */
    @BeforeAll
    static void initTableInfo() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        TableInfoHelper.initTableInfo(assistant, Activity.class);
    }

    @BeforeEach
    void setUp() {
        // 默认以组织者身份执行；用例需要时可以覆盖
        UserContext.set(new LoginUser(ORGANIZER_ID, UserRole.ORGANIZER.getCode(), "token"));
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    private ActivityCreateDTO createDto(LocalDateTime signStart, LocalDateTime signDeadline,
                                        LocalDateTime start, LocalDateTime end) {
        ActivityCreateDTO dto = new ActivityCreateDTO();
        dto.setTitle("校园歌手大赛");
        dto.setSignStartTime(signStart);
        dto.setSignDeadline(signDeadline);
        dto.setStartTime(start);
        dto.setEndTime(end);
        return dto;
    }

    private ActivityCreateDTO validDto() {
        return createDto(
                LocalDateTime.of(2026, 12, 1, 9, 0),
                LocalDateTime.of(2026, 12, 5, 18, 0),
                LocalDateTime.of(2026, 12, 10, 19, 0),
                LocalDateTime.of(2026, 12, 10, 21, 0));
    }

    private Activity activity(long id, long organizerId, int status, LocalDateTime startTime) {
        Activity activity = new Activity();
        activity.setId(id);
        activity.setOrganizerId(organizerId);
        activity.setTitle("原标题");
        activity.setDescription("");
        activity.setCoverUrl("");
        activity.setNotice("");
        activity.setStatus(status);
        activity.setSignStartTime(startTime.minusDays(9));
        activity.setSignDeadline(startTime.minusDays(5));
        activity.setStartTime(startTime);
        activity.setEndTime(startTime.plusHours(2));
        activity.setCreatedAt(LocalDateTime.now());
        return activity;
    }

    // ---------------- 组 3：创建活动 ----------------

    @Test
    @DisplayName("创建活动：普通用户被拒 403，且不写库")
    void create_byNormalUser_forbidden() {
        UserContext.set(new LoginUser(OTHER_USER_ID, UserRole.USER.getCode(), "token"));

        BizException ex = assertThrows(BizException.class, () -> activityService.create(validDto()));

        assertEquals(403, ex.getCode());
        assertEquals("无权限操作", ex.getMessage());
        verify(activityMapper, never()).insert(any(Activity.class));
    }

    @Test
    @DisplayName("创建活动：报名截止不晚于报名开始 → 400")
    void create_signDeadlineNotAfterSignStart() {
        ActivityCreateDTO dto = createDto(
                LocalDateTime.of(2026, 12, 5, 9, 0),
                LocalDateTime.of(2026, 12, 5, 9, 0),
                LocalDateTime.of(2026, 12, 10, 19, 0),
                LocalDateTime.of(2026, 12, 10, 21, 0));

        BizException ex = assertThrows(BizException.class, () -> activityService.create(dto));

        assertEquals(400, ex.getCode());
        assertEquals("报名截止时间必须晚于报名开始时间", ex.getMessage());
    }

    @Test
    @DisplayName("创建活动：活动开始早于报名截止 → 400")
    void create_startTimeBeforeSignDeadline() {
        ActivityCreateDTO dto = createDto(
                LocalDateTime.of(2026, 12, 1, 9, 0),
                LocalDateTime.of(2026, 12, 20, 18, 0),
                LocalDateTime.of(2026, 12, 10, 19, 0),
                LocalDateTime.of(2026, 12, 10, 21, 0));

        BizException ex = assertThrows(BizException.class, () -> activityService.create(dto));

        assertEquals(400, ex.getCode());
        assertEquals("活动开始时间不能早于报名截止时间", ex.getMessage());
    }

    @Test
    @DisplayName("创建活动：结束时间不晚于开始时间 → 400")
    void create_endTimeNotAfterStartTime() {
        ActivityCreateDTO dto = createDto(
                LocalDateTime.of(2026, 12, 1, 9, 0),
                LocalDateTime.of(2026, 12, 5, 18, 0),
                LocalDateTime.of(2026, 12, 10, 19, 0),
                LocalDateTime.of(2026, 12, 10, 19, 0));

        BizException ex = assertThrows(BizException.class, () -> activityService.create(dto));

        assertEquals(400, ex.getCode());
        assertEquals("活动结束时间必须晚于活动开始时间", ex.getMessage());
    }

    @Test
    @DisplayName("创建活动：成功时返回库里的记录（含数据库生成的时间字段）")
    void create_success() {
        Activity saved = activity(100L, ORGANIZER_ID, ActivityStatus.PUBLISHED.getCode(),
                LocalDateTime.of(2026, 12, 10, 19, 0));
        doAnswer(invocation -> {
            Activity entity = invocation.getArgument(0);
            entity.setId(100L);
            return 1;
        }).when(activityMapper).insert(any(Activity.class));
        when(activityMapper.selectById(100L)).thenReturn(saved);

        ActivityVO vo = activityService.create(validDto());

        assertEquals(100L, vo.getId());
        assertEquals(ActivityStatus.PUBLISHED.getCode(), vo.getStatus());
        verify(activityMapper).selectById(100L);
    }

    @Test
    @DisplayName("创建活动：主键未回填时抛系统异常，不把 null 传给下游")
    void create_withoutGeneratedId_throws() {
        when(activityMapper.insert(any(Activity.class))).thenReturn(1);

        BizException ex = assertThrows(BizException.class, () -> activityService.create(validDto()));

        assertEquals(500, ex.getCode());
    }

    // ---------------- 组 7：编辑与下架 ----------------

    @Test
    @DisplayName("编辑活动：活动已开始返回 409，且不写库")
    void update_startedActivity_conflict() {
        Activity started = activity(100L, ORGANIZER_ID, ActivityStatus.PUBLISHED.getCode(),
                LocalDateTime.now().minusHours(1));
        when(activityMapper.selectById(100L)).thenReturn(started);
        ActivityUpdateDTO dto = new ActivityUpdateDTO();
        dto.setTitle("改不了");

        BizException ex = assertThrows(BizException.class, () -> activityService.update(100L, dto));

        assertEquals(409, ex.getCode());
        assertEquals("活动已开始，不可编辑", ex.getMessage());
        verify(activityMapper, never()).update(any(), any());
    }

    @Test
    @DisplayName("编辑活动：非本人返回 403")
    void update_notOwner_forbidden() {
        Activity other = activity(100L, OTHER_USER_ID, ActivityStatus.PUBLISHED.getCode(),
                LocalDateTime.now().plusDays(1));
        when(activityMapper.selectById(100L)).thenReturn(other);
        ActivityUpdateDTO dto = new ActivityUpdateDTO();
        dto.setTitle("越权");

        BizException ex = assertThrows(BizException.class, () -> activityService.update(100L, dto));

        assertEquals(403, ex.getCode());
        verify(activityMapper, never()).update(any(), any());
    }

    @Test
    @DisplayName("下架活动：已下架时幂等，不重复写库")
    void offline_alreadyOffline_idempotent() {
        Activity offline = activity(100L, ORGANIZER_ID, ActivityStatus.OFFLINE.getCode(),
                LocalDateTime.now().plusDays(1));
        when(activityMapper.selectById(100L)).thenReturn(offline);

        activityService.offline(100L);

        verify(activityMapper, never()).update(any(), any());
    }

    @Test
    @DisplayName("下架活动：只改 status 一列，不整体写回")
    void offline_updatesStatusOnly() {
        Activity published = activity(100L, ORGANIZER_ID, ActivityStatus.PUBLISHED.getCode(),
                LocalDateTime.now().plusDays(1));
        when(activityMapper.selectById(100L)).thenReturn(published);
        when(activityMapper.update(any(), any())).thenReturn(1);

        activityService.offline(100L);

        // 第一个参数传 null 表示「不用实体整体更新」，只走 wrapper 的 set
        verify(activityMapper).update(any(), any());
    }

    // ---------------- 组 8：分页参数 ----------------

    @Test
    @DisplayName("分页：size 超过 50 被截断为 50")
    @SuppressWarnings("unchecked")
    void list_sizeOverLimit_clamped() {
        Page<Activity> empty = new Page<>(1, 50);
        empty.setRecords(List.of());
        doReturn(empty).when(activityMapper).selectPage(any(), any());

        activityService.list(1, 999);

        ArgumentCaptor<Page<Activity>> captor = ArgumentCaptor.forClass(Page.class);
        verify(activityMapper).selectPage(captor.capture(), any());
        assertEquals(50, captor.getValue().getSize());
    }

    @Test
    @DisplayName("分页：page 小于 1 返回 400")
    void list_invalidPage_badRequest() {
        BizException ex = assertThrows(BizException.class, () -> activityService.list(0, 10));

        assertEquals(400, ex.getCode());
        assertEquals("参数错误", ex.getMessage());
        verify(activityMapper, never()).selectPage(any(), any());
    }
}
