package com.campusevent.model.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 活动。MVP 阶段 total_quota 恒为 NULL，表示不限名额。
 */
@Data
@TableName("tb_activity")
public class Activity {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 组织者用户 id */
    private Long organizerId;

    private String title;

    /** 活动说明，含具体时间与地点 */
    private String description;

    private String coverUrl;

    /** 最新公告 */
    private String notice;

    /** 总名额，NULL 表示不限 */
    private Integer totalQuota;

    private LocalDateTime signStartTime;

    private LocalDateTime signDeadline;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    /** 0 已发布 / 1 已下架，取值见 ActivityStatus */
    private Integer status;

    private LocalDateTime createdAt;

    /**
     * 更新时绝不写这一列，交给数据库的 ON UPDATE CURRENT_TIMESTAMP。
     * 否则 MP 会把实体里读出来的旧值写回 SET，MySQL 认为已显式赋值，不再自动更新。
     */
    @TableField(updateStrategy = FieldStrategy.NEVER)
    private LocalDateTime updatedAt;
}
