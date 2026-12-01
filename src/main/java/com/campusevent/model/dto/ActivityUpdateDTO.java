package com.campusevent.model.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 编辑活动入参。四个时间字段发布后不可改，因此不在入参里。
 */
@Schema(description = "编辑活动入参")
@Data
public class ActivityUpdateDTO {

    @Schema(description = "活动标题，1-64 字", example = "校园歌手大赛（改期）")
    @NotBlank(message = "活动标题不能为空")
    @Size(max = 64, message = "活动标题最多 64 个字符")
    private String title;

    @Schema(description = "活动说明，最多 512 字")
    @Size(max = 512, message = "活动说明最多 512 个字符")
    private String description;

    @Schema(description = "封面图 URL，可为空；非空时须为 http(s) 链接")
    @Size(max = 255, message = "封面图地址最多 255 个字符")
    @Pattern(regexp = "^$|^https?://.+$", message = "封面图需为 http(s) 链接")
    private String coverUrl;

    @Schema(description = "最新公告，最多 512 字")
    @Size(max = 512, message = "公告最多 512 个字符")
    private String notice;
}
