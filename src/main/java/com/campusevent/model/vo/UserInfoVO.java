package com.campusevent.model.vo;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class UserInfoVO {

    private Long id;

    private String phone;

    private String nickname;

    private Integer role;
}
