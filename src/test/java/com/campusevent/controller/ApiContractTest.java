package com.campusevent.controller;

import com.campusevent.common.exception.BizException;
import com.campusevent.interceptor.LoginRequiredInterceptor;
import com.campusevent.interceptor.TokenRefreshInterceptor;
import com.campusevent.model.vo.ActivityVO;
import com.campusevent.model.vo.PageVO;
import com.campusevent.model.vo.UserInfoVO;
import com.campusevent.service.ActivityService;
import com.campusevent.service.RegistrationService;
import com.campusevent.service.UserService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 接口契约测试：只验证单元测试证明不了的三件事。
 * <p>
 * 1. HTTP 状态码是否与 Result.code 同值（BizException(409) 必须真的返回 409）
 * 2. 拦截器白名单是否正确（公开接口放行、受保护接口 401）
 * 3. @Valid 失败是否转成 400 + 字段提示，响应结构是否稳定
 * <p>
 * 业务规则本身已有 Service 单元测试覆盖，这里不重复。
 */
@WebMvcTest(controllers = {UserController.class, ActivityController.class, RegistrationController.class})
@Import({TokenRefreshInterceptor.class, LoginRequiredInterceptor.class})
class ApiContractTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private UserService userService;

    @MockBean
    private ActivityService activityService;

    @MockBean
    private RegistrationService registrationService;

    // 主类上的 @MapperScan 在切片里仍会注册 Mapper，但没有 SqlSessionFactory，
    // 这里一并 mock 掉才能让容器启动
    @MockBean
    private com.campusevent.mapper.UserMapper userMapper;

    @MockBean
    private com.campusevent.mapper.ActivityMapper activityMapper;

    @MockBean
    private com.campusevent.mapper.RegistrationMapper registrationMapper;

    @MockBean
    private StringRedisTemplate stringRedisTemplate;

    /** MockMvc 默认按 ISO-8859-1 取响应体，中文会乱码，这里显式按 UTF-8 解析 */
    private JsonNode body(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    /** 让 TokenRefreshInterceptor 能从 Redis 解析出登录态，受保护接口才会走到 Service */
    @SuppressWarnings("unchecked")
    private void givenLoggedIn() {
        ValueOperations<String, String> ops = mock(ValueOperations.class);
        when(stringRedisTemplate.opsForValue()).thenReturn(ops);
        when(ops.get("login:token:t1")).thenReturn("10:0");
    }

    // ---------------- 拦截器白名单 ----------------

    @Test
    @DisplayName("未登录访问受保护接口：HTTP 401 且 body.code 也是 401")
    void protectedApi_withoutToken_unauthorized() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/user/me"))
                .andExpect(status().isUnauthorized())
                .andReturn();

        JsonNode json = body(result);
        assertEquals(401, json.get("code").asInt());
        assertEquals("请先登录", json.get("message").asText());
        assertTrue(json.get("data").isNull());
    }

    @Test
    @DisplayName("未登录访问活动列表：公开，放行")
    void activityList_withoutToken_ok() throws Exception {
        when(activityService.list(1, 10)).thenReturn(new PageVO<>(0, 1, 10, List.of()));

        MvcResult result = mockMvc.perform(get("/api/activity"))
                .andExpect(status().isOk())
                .andReturn();

        assertEquals(0, body(result).get("code").asInt());
    }

    @Test
    @DisplayName("未登录访问活动详情：公开，放行")
    void activityDetail_withoutToken_ok() throws Exception {
        ActivityVO vo = new ActivityVO();
        vo.setId(1L);
        vo.setTitle("校园歌手大赛");
        when(activityService.detail(1L)).thenReturn(vo);

        mockMvc.perform(get("/api/activity/1")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("未登录访问报名名单：不是公开读，必须 401")
    void registrations_withoutToken_unauthorized() throws Exception {
        // 这条守的是白名单的边界：/api/activity/{id} 公开，
        // 但 /api/activity/{id}/registrations 不能因为路径前缀相同被一起放行
        mockMvc.perform(get("/api/activity/1/registrations"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("带合法 token：放行并续期 30 分钟")
    void protectedApi_withToken_ok() throws Exception {
        givenLoggedIn();
        when(userService.me()).thenReturn(new UserInfoVO(10L, "13900001111", "小明", 0));

        MvcResult result = mockMvc.perform(get("/api/user/me")
                        .header("Authorization", "Bearer t1"))
                .andExpect(status().isOk())
                .andReturn();

        assertEquals(10, body(result).get("data").get("id").asInt());
        verify(stringRedisTemplate).expire(eq("login:token:t1"), eq(Duration.ofMinutes(30)));
    }

    // ---------------- 状态码与 code 同值 ----------------

    @Test
    @DisplayName("Service 抛 409：HTTP 状态码也是 409")
    void duplicateRegistration_conflict() throws Exception {
        givenLoggedIn();
        org.mockito.Mockito.doThrow(new BizException(409, "已报名"))
                .when(registrationService).register(eq(1L), org.mockito.ArgumentMatchers.any());

        MvcResult result = mockMvc.perform(post("/api/activity/1/register")
                        .header("Authorization", "Bearer t1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"realName\":\"李明\",\"studentNo\":\"2023010101\"}"))
                .andExpect(status().isConflict())
                .andReturn();

        JsonNode json = body(result);
        assertEquals(409, json.get("code").asInt());
        assertEquals("已报名", json.get("message").asText());
    }

    @Test
    @DisplayName("Service 抛 403：HTTP 状态码也是 403")
    void forbidden_forbidden() throws Exception {
        givenLoggedIn();
        org.mockito.Mockito.doThrow(new BizException(403, "无权限操作"))
                .when(activityService).offline(1L);

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .put("/api/activity/1/offline")
                        .header("Authorization", "Bearer t1"))
                .andExpect(status().isForbidden());
    }

    // ---------------- 参数校验 ----------------

    @Test
    @DisplayName("请求体校验失败：400 + 字段提示，不进 Service")
    void invalidRequest_notValidated() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/user/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"phone\":\"123\",\"password\":\"123456\"}"))
                .andExpect(status().isBadRequest())
                .andReturn();

        JsonNode json = body(result);
        assertEquals(400, json.get("code").asInt());
        assertEquals("手机号格式不正确", json.get("message").asText());
    }
}
