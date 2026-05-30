package com.frontleaves.plugins.emoney.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;

/**
 * {@link AmountConverter} 的单元测试
 * <p>
 * 验证元与分之间的精确转换，重点覆盖浮点数精度边界情况。
 *
 * @author xiao_lfeng
 * @version 1.0.0
 * @since 1.0.0
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("金额转换工具 AmountConverter 测试")
class AmountConverterTest {

    @Test
    @DisplayName("yuanToFen 正常值：1.23 元 → 123 分")
    void yuanToFen_normal() {
        assertEquals(123L, AmountConverter.yuanToFen(1.23));
    }

    @Test
    @DisplayName("yuanToFen 0.01 元 → 1 分（最小正数精度）")
    void yuanToFen_cent() {
        assertEquals(1L, AmountConverter.yuanToFen(0.01));
    }

    @Test
    @DisplayName("yuanToFen 大额：999999.99 元 → 99999999 分")
    void yuanToFen_large() {
        assertEquals(99999999L, AmountConverter.yuanToFen(999999.99));
    }

    @Test
    @DisplayName("yuanToFen 零：0.0 元 → 0 分")
    void yuanToFen_zero() {
        assertEquals(0L, AmountConverter.yuanToFen(0.0));
    }

    @Test
    @DisplayName("yuanToFen 负零：-0.0 元 → 0 分")
    void yuanToFen_negativeZero() {
        assertEquals(0L, AmountConverter.yuanToFen(-0.0));
    }

    @Test
    @DisplayName("yuanToFen 精度修正：0.1 + 0.2 元 → 30 分（浮点数精度补偿）")
    void yuanToFen_precision() {
        assertEquals(30L, AmountConverter.yuanToFen(0.1 + 0.2));
    }

    @Test
    @DisplayName("yuanToFen NaN 输入：抛出 IllegalArgumentException")
    void yuanToFen_nan() {
        assertThrows(IllegalArgumentException.class,
                () -> AmountConverter.yuanToFen(Double.NaN));
    }

    @Test
    @DisplayName("yuanToFen Infinity 输入：抛出 IllegalArgumentException")
    void yuanToFen_infinity() {
        assertThrows(IllegalArgumentException.class,
                () -> AmountConverter.yuanToFen(Double.POSITIVE_INFINITY));
    }

    @Test
    @DisplayName("fenToYuan 正常值：123 分 → 1.23 元")
    void fenToYuan_normal() {
        assertEquals(1.23, AmountConverter.fenToYuan(123L), 0.0001);
    }

    @Test
    @DisplayName("fenToYuan 小额：1 分 → 0.01 元")
    void fenToYuan_small() {
        assertEquals(0.01, AmountConverter.fenToYuan(1L), 0.0001);
    }
}
