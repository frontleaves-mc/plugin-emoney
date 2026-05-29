package com.frontleaves.plugins.emoney.services;

import net.milkbowl.vault.economy.Economy;
import net.milkbowl.vault.economy.EconomyResponse;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

import java.util.logging.Logger;

/**
 * 经济服务层，封装 Vault 经济 API 的操作。
 * <p>
 * 所有经济相关的账户查询与余额变动均通过本类完成，
 * 返回 {@link EconomyResult} 以明确操作结果。
 *
 * @author xiao_lfeng
 * @version 1.0.0
 */
public class EconomyService {

    private final Economy economy;
    private final Logger logger;

    /**
     * 构造经济服务实例。
     *
     * @param economy Vault 经济 API 实例，不可为 null
     */
    public EconomyService(@NotNull Economy economy) {
        if (economy == null) {
            this.logger = Logger.getLogger(EconomyService.class.getName());
            this.logger.warning("Vault Economy provider 为 null，经济服务将不可用");
            this.economy = null;
        } else {
            this.economy = economy;
            this.logger = null;
        }
    }

    /**
     * 检查指定玩家是否拥有经济账户。
     *
     * @param player 待检查的玩家，不可为 null
     * @return 若账户存在则返回 true，否则返回 false
     */
    public boolean hasAccount(@NotNull OfflinePlayer player) {
        if (economy == null) {
            return false;
        }
        return this.economy.hasAccount(player);
    }

    /**
     * 获取指定玩家的当前余额。
     *
     * @param player 待查询的玩家，不可为 null
     * @return 玩家当前余额；若账户不存在则返回 0.0
     */
    public double getBalance(@NotNull OfflinePlayer player) {
        if (economy == null) {
            return 0.0;
        }
        if (!this.hasAccount(player)) {
            return 0.0;
        }
        return this.economy.getBalance(player);
    }

    /**
     * 设置指定玩家的余额为指定金额。
     *
     * @param player 待操作的玩家，不可为 null
     * @param amount 目标金额
     * @return 操作结果
     */
    public EconomyResult setBalance(@NotNull OfflinePlayer player, double amount) {
        if (Double.isNaN(amount) || Double.isInfinite(amount) || amount < 0) {
            return EconomyResult.INVALID_AMOUNT;
        }
        if (economy == null) {
            return EconomyResult.PROVIDER_ERROR;
        }
        double currentBalance = this.economy.getBalance(player);
        EconomyResponse withdrawResponse = this.economy.withdrawPlayer(player, currentBalance);
        if (withdrawResponse.type != EconomyResponse.ResponseType.SUCCESS) {
            return EconomyResult.PROVIDER_ERROR;
        }
        EconomyResponse depositResponse = this.economy.depositPlayer(player, amount);
        if (depositResponse.type != EconomyResponse.ResponseType.SUCCESS) {
            return EconomyResult.PROVIDER_ERROR;
        }
        return EconomyResult.SUCCESS;
    }

    /**
     * 为指定玩家增加余额。
     *
     * @param player 待操作的玩家，不可为 null
     * @param amount 增加的金额
     * @return 操作结果
     */
    public EconomyResult addBalance(@NotNull OfflinePlayer player, double amount) {
        if (Double.isNaN(amount) || Double.isInfinite(amount) || amount <= 0) {
            return EconomyResult.INVALID_AMOUNT;
        }
        if (economy == null) {
            return EconomyResult.PROVIDER_ERROR;
        }
        EconomyResponse response = this.economy.depositPlayer(player, amount);
        if (response.type != EconomyResponse.ResponseType.SUCCESS) {
            return EconomyResult.PROVIDER_ERROR;
        }
        return EconomyResult.SUCCESS;
    }

    /**
     * 从指定玩家扣除余额。
     *
     * @param player 待操作的玩家，不可为 null
     * @param amount 扣除的金额
     * @return 操作结果
     */
    public EconomyResult removeBalance(@NotNull OfflinePlayer player, double amount) {
        if (Double.isNaN(amount) || Double.isInfinite(amount) || amount <= 0) {
            return EconomyResult.INVALID_AMOUNT;
        }
        if (economy == null) {
            return EconomyResult.PROVIDER_ERROR;
        }
        if (this.getBalance(player) < amount) {
            return EconomyResult.INSUFFICIENT_FUNDS;
        }
        EconomyResponse response = this.economy.withdrawPlayer(player, amount);
        if (response.type == EconomyResponse.ResponseType.FAILURE) {
            if (response.errorMessage != null && response.errorMessage.toLowerCase().contains("insufficient")) {
                return EconomyResult.INSUFFICIENT_FUNDS;
            }
            return EconomyResult.PROVIDER_ERROR;
        }
        return EconomyResult.SUCCESS;
    }
}
