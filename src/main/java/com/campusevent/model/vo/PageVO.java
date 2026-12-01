package com.campusevent.model.vo;

import com.baomidou.mybatisplus.core.metadata.IPage;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

@Schema(description = "分页结果")
@Data
@AllArgsConstructor
public class PageVO<T> {

    @Schema(description = "总条数", example = "42")
    private long total;

    @Schema(description = "当前页，从 1 开始", example = "1")
    private long page;

    @Schema(description = "每页条数", example = "10")
    private long size;

    @Schema(description = "当前页数据，无数据时为 []")
    private List<T> list;

    public static <T> PageVO<T> of(IPage<T> page) {
        return new PageVO<>(page.getTotal(), page.getCurrent(), page.getSize(), page.getRecords());
    }

    public static <T> PageVO<T> of(IPage<?> page, List<T> converted) {
        return new PageVO<>(page.getTotal(), page.getCurrent(), page.getSize(), converted);
    }
}
