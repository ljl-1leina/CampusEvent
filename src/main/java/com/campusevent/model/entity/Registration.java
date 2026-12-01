package com.campusevent.model.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 报名记录。一人一活动最多一条，由 uk_activity_user 唯一索引保证。
 * <p>
 * 取消报名是物理删除，所以这张表里只有"当前有效的报名"，没有状态字段。
 * 重新报名会插入一条新记录，created_at 即新的报名时间。
 */
@Data
@TableName("tb_registration")
public class Registration {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long activityId;

    private Long userId;

    private String realName;

    private String studentNo;

    /** 报名手机号，报名时取自账号，不接受客户端传入 */
    private String phone;

    private String remark;

    /** 报名时间 */
    private LocalDateTime createdAt;

    /**
     * 更新时绝不写这一列，交给数据库的 ON UPDATE CURRENT_TIMESTAMP。
     */
    @TableField(updateStrategy = FieldStrategy.NEVER)
    private LocalDateTime updatedAt;
}
