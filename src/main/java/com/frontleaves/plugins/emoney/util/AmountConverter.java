package com.frontleaves.plugins.emoney.util;

import org.jetbrains.annotations.Contract;

/**
 * 金额转换工具类，提供元与分之间的精确转换。
 * <p>
 * 使用 {@link Math#round(double)} 进行舍入，避免浮点数精度丢失问题。
 * 所有金额以分为单位存储，对外暴露以元为单位的接口。
 *
 * @author xiao_lfeng
 * @version 1.0.0
 * @since 1.0.0
 */
public final class AmountConverter {

    private AmountConverter() {
    }

    /**
     * 将元转换为分。
     * <p>
     * 使用 {@code Math.round(yuan * 100.0)} 进行舍入，而非 {@code (long) (yuan * 100)}，
     * 以避免浮点数精度导致的截断错误（如 {@code 1.999999999 * 100 = 199} 而非 {@code 200}）。
     *
     * @param yuan 金额（元），支持正数、零和负数
     * @return 金额（分），精确到整数位
     * @throws IllegalArgumentException 当金额为 {@link Double#NaN} 或无穷大时抛出
     */
    @Contract(pure = true)
    public static long yuanToFen(double yuan) {
        if (Double.isNaN(yuan)) {
            throw new IllegalArgumentException("金额不能为 NaN");
        }
        if (Double.isInfinite(yuan)) {
            throw new IllegalArgumentException("金额不能为无穷大");
        }
        return Math.round(yuan * 100.0);
    }

    /**
     * 将分转换为元。
     * <p>
     * 使用 {@code fen / 100.0} 进行转换，结果保留两位小数精度。
     *
     * @param fen 金额（分），支持正数、零和负数
     * @return 金额（元）
     */
    @Contract(pure = true)
    public static double fenToYuan(long fen) {
        return fen / 100.0;
    }
}
