package com.campusevent.model.dto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 组 1、组 4 里的「格式非法」用例。
 * 这类规则写在 DTO 注解上，不在 Service 里，所以直接跑 Bean Validation，不起 Spring 容器。
 */
class DtoValidationTest {

    private static ValidatorFactory factory;

    private static Validator validator;

    @BeforeAll
    static void init() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void close() {
        factory.close();
    }

    private static void assertViolated(Object dto, String expectedMessage) {
        Set<ConstraintViolation<Object>> violations = validator.validate(dto);
        assertTrue(
                violations.stream().anyMatch(v -> v.getMessage().equals(expectedMessage)),
                () -> "期望出现校验提示「" + expectedMessage + "」，实际为 "
                        + violations.stream().map(ConstraintViolation::getMessage).toList());
    }

    // ---------------- 注册 ----------------

    @Test
    @DisplayName("注册：手机号不是 11 位数字被拒")
    void register_invalidPhone() {
        UserRegisterDTO dto = new UserRegisterDTO();
        dto.setPhone("123");
        dto.setPassword("123456");

        assertViolated(dto, "手机号格式不正确");
    }

    @Test
    @DisplayName("注册：密码少于 6 位被拒")
    void register_shortPassword() {
        UserRegisterDTO dto = new UserRegisterDTO();
        dto.setPhone("13900001111");
        dto.setPassword("12345");

        assertViolated(dto, "密码长度需为 6-32 位");
    }

    @Test
    @DisplayName("注册：手机号为空被拒")
    void register_blankPhone() {
        UserRegisterDTO dto = new UserRegisterDTO();
        dto.setPassword("123456");

        assertViolated(dto, "手机号不能为空");
    }

    // ---------------- 报名 ----------------

    @Test
    @DisplayName("报名：姓名只有 1 个字被拒")
    void registration_shortName() {
        RegistrationCreateDTO dto = new RegistrationCreateDTO();
        dto.setRealName("李");
        dto.setStudentNo("2023010101");

        assertViolated(dto, "真实姓名需为 2-20 个字符");
    }

    @Test
    @DisplayName("报名：学号含字母数字以外的字符被拒")
    void registration_invalidStudentNo() {
        RegistrationCreateDTO dto = new RegistrationCreateDTO();
        dto.setRealName("李明");
        dto.setStudentNo("20230101-01");

        assertViolated(dto, "学号需为 4-20 位字母或数字");
    }

    // ---------------- 创建活动 ----------------

    @Test
    @DisplayName("创建活动：标题为空被拒")
    void activity_blankTitle() {
        ActivityCreateDTO dto = validActivityDto();
        dto.setTitle("   ");

        assertViolated(dto, "活动标题不能为空");
    }

    @Test
    @DisplayName("创建活动：封面图不是 http(s) 链接被拒")
    void activity_invalidCoverUrl() {
        ActivityCreateDTO dto = validActivityDto();
        dto.setCoverUrl("ftp://example.com/a.png");

        assertViolated(dto, "封面图需为 http(s) 链接");
    }

    @Test
    @DisplayName("创建活动：缺少报名开始时间被拒")
    void activity_missingSignStartTime() {
        ActivityCreateDTO dto = validActivityDto();
        dto.setSignStartTime(null);

        assertViolated(dto, "报名开始时间不能为空");
    }

    private ActivityCreateDTO validActivityDto() {
        ActivityCreateDTO dto = new ActivityCreateDTO();
        dto.setTitle("校园歌手大赛");
        dto.setSignStartTime(LocalDateTime.of(2026, 12, 1, 9, 0));
        dto.setSignDeadline(LocalDateTime.of(2026, 12, 5, 18, 0));
        dto.setStartTime(LocalDateTime.of(2026, 12, 10, 19, 0));
        dto.setEndTime(LocalDateTime.of(2026, 12, 10, 21, 0));
        return dto;
    }
}
