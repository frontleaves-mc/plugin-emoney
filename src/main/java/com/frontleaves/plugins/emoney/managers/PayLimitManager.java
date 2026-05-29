package com.frontleaves.plugins.emoney.managers;

import com.frontleaves.plugins.emoney.config.EmoneyConfig;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 转账限制管理器。
 * <p>
 * 负责管理玩家转账行为的限制，包括冷却时间、每日转账限额、接收转账开关等。
 * 玩家数据存储路径为 {@code plugin.getDataFolder()/userdata/<uuid>.yml}。
 *
 * @author xiao_lfeng
 * @version 1.0.0
 */
public class PayLimitManager {

    private final JavaPlugin plugin;
    private final EmoneyConfig config;

    // 冷却时间 Map: playerId -> 下次可转账时间戳（毫秒）
    private final Map<UUID, Long> cooldownMap = new HashMap<>();

    // 每日已转账金额 Map: playerId -> 今日已转账总额
    private final Map<UUID, Double> dailyTransferredMap = new HashMap<>();

    // 接收转账开关 Map: playerId -> 是否开启接收
    private final Map<UUID, Boolean> receivingEnabledMap = new HashMap<>();

    // 每日重置日期 Map: playerId -> 上次重置日期（yyyy-MM-dd）
    private final Map<UUID, String> dailyResetDateMap = new HashMap<>();

    /**
     * 构造转账限制管理器。
     *
     * @param plugin 插件实例
     * @param config 配置实例
     */
    public PayLimitManager(@NotNull JavaPlugin plugin, @NotNull EmoneyConfig config) {
        this.plugin = plugin;
        this.config = config;
    }

    /**
     * 检查玩家是否可以进行指定金额的转账。
     * <p>
     * 验证冷却时间、单笔限额、每日限额等条件。
     *
     * @param playerId 玩家 UUID
     * @param amount   转账金额
     * @return 如果可以转账返回 {@code true}，否则返回 {@code false}
     */
    public boolean canPay(@NotNull UUID playerId, double amount) {
        this.loadPlayerData(playerId);
        if (amount < config.getPayMinAmount()) {
            return false;
        }
        if (amount > config.getPayMaxAmount()) {
            return false;
        }
        double dailyTransferred = dailyTransferredMap.getOrDefault(playerId, 0.0);
        if (dailyTransferred + amount > config.getPayDailyLimit()) {
            return false;
        }
        long nextAvailable = cooldownMap.getOrDefault(playerId, 0L);
        if (System.currentTimeMillis() < nextAvailable) {
            return false;
        }
        return true;
    }

    /**
     * 记录玩家转账行为。
     * <p>
     * 更新冷却时间和每日已转账金额。
     *
     * @param playerId 玩家 UUID
     * @param amount   转账金额
     */
    public void recordPay(@NotNull UUID playerId, double amount) {
        long cooldownEnd = System.currentTimeMillis() + config.getPayCooldown() * 1000;
        cooldownMap.put(playerId, cooldownEnd);
        double newDaily = dailyTransferredMap.getOrDefault(playerId, 0.0) + amount;
        dailyTransferredMap.put(playerId, newDaily);
        this.savePlayerData(playerId);
    }

    /**
     * 检查玩家是否开启了接收转账功能。
     *
     * @param playerId 玩家 UUID
     * @return 如果开启接收返回 {@code true}，否则返回 {@code false}
     */
    public boolean isReceivingEnabled(@NotNull UUID playerId) {
        this.loadPlayerData(playerId);
        return receivingEnabledMap.getOrDefault(playerId, true);
    }

    /**
     * 切换玩家接收转账开关状态。
     *
     * @param playerId 玩家 UUID
     * @return 切换后的新状态，{@code true} 表示开启接收，{@code false} 表示关闭接收
     */
    public boolean toggleReceiving(@NotNull UUID playerId) {
        this.loadPlayerData(playerId);
        boolean current = this.isReceivingEnabled(playerId);
        boolean next = !current;
        receivingEnabledMap.put(playerId, next);
        this.savePlayerData(playerId);
        return next;
    }

    /**
     * 从文件加载玩家转账限制数据。
     *
     * @param playerId 玩家 UUID
     */
    public void loadPlayerData(@NotNull UUID playerId) {
        if (cooldownMap.containsKey(playerId)) {
            return;
        }
        File userFile = new File(plugin.getDataFolder(), "userdata/" + playerId.toString() + ".yml");
        if (!userFile.exists()) {
            cooldownMap.put(playerId, 0L);
            dailyTransferredMap.put(playerId, 0.0);
            receivingEnabledMap.put(playerId, true);
            dailyResetDateMap.put(playerId, LocalDate.now().toString());
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(userFile);
        boolean receiving = yaml.getBoolean("pay-toggle", true);
        double dailyTransferred = yaml.getDouble("daily-transferred", 0.0);
        String resetDate = yaml.getString("daily-reset-date", LocalDate.now().toString());
        String today = LocalDate.now().toString();
        if (!today.equals(resetDate)) {
            dailyTransferred = 0.0;
            resetDate = today;
        }
        cooldownMap.put(playerId, 0L);
        dailyTransferredMap.put(playerId, dailyTransferred);
        receivingEnabledMap.put(playerId, receiving);
        dailyResetDateMap.put(playerId, resetDate);
    }

    /**
     * 保存玩家转账限制数据到文件。
     *
     * @param playerId 玩家 UUID
     */
    public void savePlayerData(@NotNull UUID playerId) {
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            File userDir = new File(plugin.getDataFolder(), "userdata");
            if (!userDir.exists()) {
                userDir.mkdirs();
            }
            File userFile = new File(userDir, playerId.toString() + ".yml");
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.set("pay-toggle", receivingEnabledMap.getOrDefault(playerId, true));
            yaml.set("daily-transferred", dailyTransferredMap.getOrDefault(playerId, 0.0));
            yaml.set("daily-reset-date", dailyResetDateMap.getOrDefault(playerId, LocalDate.now().toString()));
            try {
                yaml.save(userFile);
            } catch (IOException e) {
                plugin.getLogger().severe("[Emoney] 无法保存玩家数据: " + playerId + " - " + e.getMessage());
            }
        });
    }

    /**
     * 保存所有在线玩家的转账限制数据到文件。
     */
    public void saveAll() {
        for (UUID playerId : cooldownMap.keySet()) {
            this.savePlayerData(playerId);
        }
    }

    /**
     * 服务器关闭时的清理操作。
     * <p>
     * 保存所有数据并释放资源。
     */
    public void onServerShutdown() {
        this.saveAll();
    }
}
