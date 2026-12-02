package com.campusevent.common.util;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusevent.common.exception.BizException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 分页参数的统一处理规则，对应 mvp.md §5.1。
 */
class PagesTest {

    @Test
    @DisplayName("正常参数原样透传")
    void normal() {
        Page<Object> page = Pages.of(2, 10);

        assertEquals(2, page.getCurrent());
        assertEquals(10, page.getSize());
    }

    @Test
    @DisplayName("size 超过 50 截断为 50，不报错")
    void sizeOverLimit() {
        Page<Object> page = Pages.of(1, 999);

        assertEquals(50, page.getSize());
    }

    @Test
    @DisplayName("size 正好等于 50 时不被截断")
    void sizeAtLimit() {
        assertEquals(50, Pages.of(1, 50).getSize());
    }

    @Test
    @DisplayName("page 小于 1 返回 400")
    void invalidPage() {
        BizException ex = assertThrows(BizException.class, () -> Pages.of(0, 10));

        assertEquals(400, ex.getCode());
        assertEquals("参数错误", ex.getMessage());
    }

    @Test
    @DisplayName("size 小于 1 返回 400")
    void invalidSize() {
        BizException ex = assertThrows(BizException.class, () -> Pages.of(1, 0));

        assertEquals(400, ex.getCode());
    }
}
