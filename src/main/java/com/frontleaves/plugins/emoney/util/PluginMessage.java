package com.frontleaves.plugins.emoney.util;

import com.frontleaves.plugins.emoney.config.EmoneyConfig;
import com.frontleaves.plugins.lib.message.ConsoleSender;
import com.frontleaves.plugins.lib.message.Message;
import com.frontleaves.plugins.lib.message.MessageBuilder;
import com.frontleaves.plugins.lib.message.PlayerSender;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * 插件消息统一工具类，封装 {@link Message} API 与 i18n 消息模板。
 * <p>
 * 将 {@code Message.of(plugin, "经济")} 的重复调用封装为静态工具方法，
 * 同时提供基于语言配置的消息模板获取与占位符替换功能。
 * <p>
 * 使用示例：
 * <pre>{@code
 * // 控制台日志
 * PluginMessage.console(plugin).info("插件启动完成");
 *
 * // 向玩家发送消息
 * PluginMessage.player(plugin, playerUuid).sendMessage("欢迎回来");
 *
 * // 发送 i18n 消息模板
 * PluginMessage.sendConfigMessage(config, sender, "balance.query", "player", "Steve");
 * }</pre>
 *
 * @author xiao_lfeng
 * @version 1.0.0
 * @since 1.0.0
 */
public final class PluginMessage {

    /**
     * 模块标签名，对应 {@link Message#of(JavaPlugin, String)} 的第二个参数。
     */
    private static final String MODULE_TAG = "经济";

    private PluginMessage() {
    }

    // ─── 快捷构建方法 ──────────────────────────────────────

    /**
     * 获取消息构建器。
     * <p>
     * 替代 {@code Message.of(plugin, "经济")} 的快捷方法。
     *
     * @param plugin 插件实例
     * @return 消息构建器
     */
    @Contract(pure = true)
    public static @NotNull MessageBuilder of(@NotNull JavaPlugin plugin) {
        return Message.of(plugin, MODULE_TAG);
    }

    /**
     * 获取控制台消息发送器。
     *
     * @param plugin 插件实例
     * @return 控制台消息发送器
     */
    @Contract(pure = true)
    public static @NotNull ConsoleSender console(@NotNull JavaPlugin plugin) {
        return Message.of(plugin, MODULE_TAG).console();
    }

    /**
     * 获取指定玩家的消息发送器。
     *
     * @param plugin   插件实例
     * @param playerId 目标玩家 UUID
     * @return 玩家消息发送器
     */
    @Contract(pure = true)
    public static @NotNull PlayerSender player(@NotNull JavaPlugin plugin, @NotNull UUID playerId) {
        return Message.of(plugin, MODULE_TAG).player(playerId);
    }

    // ─── 通用消息发送 ──────────────────────────────────────

    /**
     * 向命令发送者发送消息。
     * <p>
     * 根据发送者类型自动选择发送方式：
     * <ul>
     *   <li>玩家：通过 {@link Message} API 发送至玩家</li>
     *   <li>其他（控制台等）：通过 {@link Message} API 发送至控制台</li>
     * </ul>
     *
     * @param plugin  插件实例
     * @param sender  命令发送者
     * @param message 要发送的消息内容
     */
    public static void sendMessage(
            @NotNull JavaPlugin plugin,
            @NotNull CommandSender sender,
            @NotNull String message
    ) {
        if (sender instanceof Player player) {
            Message.of(plugin, MODULE_TAG).player(player.getUniqueId()).sendMessage(message);
        } else {
            Message.of(plugin, MODULE_TAG).console().sendMessage(message);
        }
    }

    // ─── i18n 消息模板 ─────────────────────────────────────

    /**
     * 从语言配置中读取消息模板，进行占位符替换后返回。
     * <p>
     * 支持占位符替换，格式为 {@code {key}}，替换值通过 replacements 参数传入，
     * 格式为 {@code key1, value1, key2, value2, ...}。
     *
     * @param config       插件配置持有者
     * @param key          语言文件中的消息键
     * @param replacements 占位符替换键值对（key1, value1, key2, value2, ...）
     * @return 替换后的消息字符串
     */
    @Contract(pure = true)
    public static @NotNull String formatMessage(
            @NotNull EmoneyConfig config,
            @NotNull String key,
            @Nullable String... replacements
    ) {
        String message = config.getMessage(key);
        if (replacements != null && replacements.length >= 2) {
            for (int i = 0; i < replacements.length - 1; i += 2) {
                message = message.replace("{" + replacements[i] + "}", replacements[i + 1]);
            }
        }
        return message;
    }

    /**
     * 从语言配置中读取消息模板并发送给命令发送者。
     * <p>
     * 支持占位符替换，格式为 {@code {key}}，替换值通过 replacements 参数传入，
     * 格式为 {@code key1, value1, key2, value2, ...}。
     *
     * @param config       插件配置持有者
     * @param sender       命令发送者
     * @param key          语言文件中的消息键
     * @param replacements 占位符替换键值对（key1, value1, key2, value2, ...）
     */
    public static void sendConfigMessage(
            @NotNull EmoneyConfig config,
            @NotNull CommandSender sender,
            @NotNull String key,
            @Nullable String... replacements
    ) {
        String message = formatMessage(config, key, replacements);
        sendMessage(config.getPlugin(), sender, message);
    }

    /**
     * 从语言配置中读取消息模板并发送给指定玩家。
     *
     * @param config       插件配置持有者
     * @param playerId     目标玩家 UUID
     * @param key          语言文件中的消息键
     * @param replacements 占位符替换键值对
     */
    public static void sendConfigMessage(
            @NotNull EmoneyConfig config,
            @NotNull UUID playerId,
            @NotNull String key,
            @Nullable String... replacements
    ) {
        String message = formatMessage(config, key, replacements);
        Player player = Bukkit.getPlayer(playerId);
        if (player != null) {
            Message.of(config.getPlugin(), MODULE_TAG).player(playerId).sendMessage(message);
        }
    }

    /**
     * 从语言配置中读取消息模板并向控制台发送。
     *
     * @param config       插件配置持有者
     * @param key          语言文件中的消息键
     * @param replacements 占位符替换键值对
     */
    public static void sendConfigConsole(
            @NotNull EmoneyConfig config,
            @NotNull String key,
            @Nullable String... replacements
    ) {
        String message = formatMessage(config, key, replacements);
        Message.of(config.getPlugin(), MODULE_TAG).console().sendMessage(message);
    }
}
