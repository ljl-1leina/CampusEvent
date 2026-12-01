package com.campusevent.service;

import com.campusevent.model.dto.ActivityCreateDTO;
import com.campusevent.model.dto.ActivityUpdateDTO;
import com.campusevent.model.vo.ActivityVO;
import com.campusevent.model.vo.PageVO;

public interface ActivityService {

    ActivityVO create(ActivityCreateDTO dto);

    ActivityVO update(Long id, ActivityUpdateDTO dto);

    void offline(Long id);

    PageVO<ActivityVO> list(long page, long size);

    ActivityVO detail(Long id);

    PageVO<ActivityVO> myActivities(long page, long size);
}
