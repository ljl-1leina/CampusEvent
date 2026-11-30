package com.campusevent.service;

import com.campusevent.model.dto.UserLoginDTO;
import com.campusevent.model.dto.UserRegisterDTO;
import com.campusevent.model.vo.LoginVO;
import com.campusevent.model.vo.UserInfoVO;

public interface UserService {

    UserInfoVO register(UserRegisterDTO dto);

    LoginVO login(UserLoginDTO dto);

    void logout();

    UserInfoVO me();
}
