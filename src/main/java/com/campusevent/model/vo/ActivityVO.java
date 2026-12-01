package com.campusevent.model.vo;

import com.campusevent.model.entity.Activity;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 活动信息。列表与详情共用：列表每页最多 50 条，description 带上不会造成明显负担。
 */
@Schema(description = "活动信息")
@Data
public class ActivityVO {

    @Schema(description = "活动 id", example = "1")
    private Long id;

    @Schema(description = "组织者用户 id", example = "1")
    private Long organizerId;

    @Schema(description = "活动标题", example = "校园歌手大赛")
    private String title;

    @Schema(description = "活动说明", example = "10 月 20 日 19:00，大学生活动中心")
    private String description;

    @Schema(description = "封面图 URL")
    private String coverUrl;

    @Schema(description = "最新公告")
    private String notice;

    @Schema(description = "总名额，null 表示不限", example = "null")
    private Integer totalQuota;

    @Schema(description = "报名开始时间", example = "2026-12-01T09:00:00")
    private LocalDateTime signStartTime;

    @Schema(description = "报名截止时间", example = "2026-12-05T18:00:00")
    private LocalDateTime signDeadline;

    @Schema(description = "活动开始时间", example = "2026-12-10T19:00:00")
    private LocalDateTime startTime;

    @Schema(description = "活动结束时间", example = "2026-12-10T21:00:00")
    private LocalDateTime endTime;

    @Schema(description = "状态：0 已发布 / 1 已下架", example = "0")
    private Integer status;

    @Schema(description = "创建时间")
    private LocalDateTime createdAt;

    public static ActivityVO from(Activity activity) {
        ActivityVO vo = new ActivityVO();
        vo.setId(activity.getId());
        vo.setOrganizerId(activity.getOrganizerId());
        vo.setTitle(activity.getTitle());
        vo.setDescription(activity.getDescription());
        vo.setCoverUrl(activity.getCoverUrl());
        vo.setNotice(activity.getNotice());
        vo.setTotalQuota(activity.getTotalQuota());
        vo.setSignStartTime(activity.getSignStartTime());
        vo.setSignDeadline(activity.getSignDeadline());
        vo.setStartTime(activity.getStartTime());
        vo.setEndTime(activity.getEndTime());
        vo.setStatus(activity.getStatus());
        vo.setCreatedAt(activity.getCreatedAt());
        return vo;
    }
}
