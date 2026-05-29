package com.frontleaves.plugins.emoney.papi;

import com.frontleaves.plugins.emoney.config.EmoneyConfig;
import com.frontleaves.plugins.emoney.services.EconomyService;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * PlaceholderAPI 占位符扩展，提供 %emoney_*% 系列变量。
 *
 * @author xiao_lfeng
 * @version 1.0.0
 */
public class EmoneyPlaceholderExpansion extends PlaceholderExpansion {

    private final EconomyService economyService;
    private final EmoneyConfig config;

    /**
     * 构造占位符扩展实例。
     *
     * @param economyService 经济服务实例，不可为 null
     * @param config         插件配置实例，不可为 null
     */
    public EmoneyPlaceholderExpansion(@NotNull EconomyService economyService, @NotNull EmoneyConfig config) {
        this.economyService = economyService;
        this.config = config;
    }

    @Override
    @NotNull
    public String getIdentifier() {
        return "emoney";
    }

    @Override
    @NotNull
    public String getAuthor() {
        return "xiao_lfeng";
    }

    @Override
    @NotNull
    public String getVersion() {
        return "1.0.0";
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    @Nullable
    public String onRequest(OfflinePlayer player, @NotNull String identifier) {
        if (player == null) {
            return null;
        }

        return switch (identifier) {
            case "balance" -> String.valueOf(this.economyService.getBalance(player));
            case "balance_formatted" -> {
                double balance = this.economyService.getBalance(player);
                String format = "%,." + config.getDecimalPlaces() + "f";
                yield String.format(format, balance);
            }
            case "currency" -> config.getDefaultCurrency();
            default -> null;
        };
    }
}
