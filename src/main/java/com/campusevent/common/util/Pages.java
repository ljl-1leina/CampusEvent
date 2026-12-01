package com.campusevent.common.util;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusevent.common.exception.BizException;

/**
 * 分页参数统一处理：page 从 1 开始，size 默认 10、上限 50。
 * 非法入参直接 400，超上限按上限处理（不报错）。
 */
public final class Pages {

    private static final long MAX_SIZE = 50L;

    private Pages() {
    }

    public static <T> Page<T> of(long page, long size) {
        if (page < 1 || size < 1) {
            throw new BizException(400, "参数错误");
        }
        return new Page<>(page, Math.min(size, MAX_SIZE));
    }
}
