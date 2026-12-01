package com.campusevent.service;

import com.campusevent.model.dto.RegistrationCreateDTO;
import com.campusevent.model.vo.MyRegistrationVO;
import com.campusevent.model.vo.PageVO;
import com.campusevent.model.vo.RegistrationVO;

import java.util.List;

public interface RegistrationService {

    void register(Long activityId, RegistrationCreateDTO dto);

    void cancel(Long activityId);

    List<MyRegistrationVO> myRegistrations();

    PageVO<RegistrationVO> listByActivity(Long activityId, long page, long size);
}
