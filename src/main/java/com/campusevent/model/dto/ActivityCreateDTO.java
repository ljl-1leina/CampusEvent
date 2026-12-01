package com.campusevent.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

@Schema(description = "创建活动入参")
@Data
public class ActivityCreateDTO {

    @Schema(description = "活动标题，1-64 字", example = "校园歌手大赛")
    @NotBlank(message = "活动标题不能为空")
    @Size(max = 64, message = "活动标题最多 64 个字符")
    private String title;

    @Schema(description = "活动说明，含具体时间与地点，最多 512 字", example = "10 月 20 日 19:00，大学生活动中心")
    @Size(max = 512, message = "活动说明最多 512 个字符")
    private String description;

    @Schema(description = "封面图 URL，可为空；非空时须为 http(s) 链接",
            example = "https://example.com/cover.png")
    @Size(max = 255, message = "封面图地址最多 255 个字符")
    @Pattern(regexp = "^$|^https?://.+$", message = "封面图需为 http(s) 链接")
    private String coverUrl;

    @Schema(description = "最新公告，最多 512 字")
    @Size(max = 512, message = "公告最多 512 个字符")
    private String notice;

    @Schema(description = "报名开始时间", example = "2026-12-01T09:00:00")
    @NotNull(message = "报名开始时间不能为空")
    private LocalDateTime signStartTime;

    @Schema(description = "报名截止时间", example = "2026-12-05T18:00:00")
    @NotNull(message = "报名截止时间不能为空")
    private LocalDateTime signDeadline;

    @Schema(description = "活动开始时间", example = "2026-12-10T19:00:00")
    @NotNull(message = "活动开始时间不能为空")
    private LocalDateTime startTime;

    @Schema(description = "活动结束时间", example = "2026-12-10T21:00:00")
    @NotNull(message = "活动结束时间不能为空")
    private LocalDateTime endTime;
}
