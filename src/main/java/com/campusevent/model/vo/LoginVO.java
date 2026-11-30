package com.campusevent.model.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 登录成功返回。含基础信息，省掉登录后立即调 /api/user/me。
 */
@Data
@AllArgsConstructor
public class LoginVO {

    private String token;

    private Long userId;

    private String nickname;

    private Integer role;
}
