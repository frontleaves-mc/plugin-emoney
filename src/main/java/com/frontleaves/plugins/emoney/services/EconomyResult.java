package com.frontleaves.plugins.emoney.services;

/**
 * 经济操作结果枚举。
 * <p>
 * 定义了所有经济操作可能返回的状态码，用于统一描述操作成败及失败原因。
 *
 * @author xiao_lfeng
 * @version 1.0.0
 */
public enum EconomyResult {
    /** 操作成功 */
    SUCCESS,
    /** 余额不足 */
    INSUFFICIENT_FUNDS,
    /** 账户不存在 */
    ACCOUNT_NOT_FOUND,
    /** 经济提供方内部错误 */
    PROVIDER_ERROR,
    /** 金额非法（如负数、NaN、Infinity） */
    INVALID_AMOUNT
}
