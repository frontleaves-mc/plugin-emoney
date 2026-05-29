package com.frontleaves.plugins.emoney.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * 语言文件管理器。
 * <p>
 * 负责从 {@code lang/<language>.yml} 加载语言资源，
 * 提供基于键值的消息查询，支持运行时热重载。
 *
 * @author xiao_lfeng
 * @version 1.0.0
 */
public class LangConfig {

    private static final String DEFAULT_LANGUAGE = "zh_CN";

    private final JavaPlugin plugin;
    private final String language;
    private YamlConfiguration langYaml;

    /**
     * 创建语言配置实例。
     *
     * @param plugin   插件实例
     * @param language 语言标识（如 {@code zh_CN}、{@code en_US}）
     */
    @Contract(pure = true)
    public LangConfig(@NotNull JavaPlugin plugin, @NotNull String language) {
        this.plugin = plugin;
        this.language = language;
    }

    /**
     * 加载语言文件。
     * <p>
     * 若 {@code lang/} 目录不存在则自动创建。
     * 优先从自定义 {@code lang/} 目录加载，缺失时从插件内置资源补全。
     * 当指定语言完全不存在时，回退到默认语言 {@code zh_CN} 并输出 WARN。
     */
    public void load() {
        // 1. 创建 lang/ 目录
        File langDir = new File(plugin.getDataFolder(), "lang");
        if (!langDir.exists()) {
            langDir.mkdirs();
        }

        // 2. 校验语言代码
        String effectiveLanguage = this.sanitizeLanguage(language);
        if (!effectiveLanguage.equals(language)) {
            plugin.getLogger().warning(String.format(
                    "语言代码 '%s' 包含非法字符，已回退到 '%s'", language, effectiveLanguage));
        }

        // 3. 尝试加载自定义语言文件
        File customLangFile = new File(langDir, effectiveLanguage + ".yml");
        if (customLangFile.exists()) {
            langYaml = YamlConfiguration.loadConfiguration(customLangFile);
        } else {
            // 4. 自定义不存在，尝试加载内置
            InputStream builtIn = plugin.getResource("lang/" + effectiveLanguage + ".yml");
            if (builtIn != null) {
                try (InputStream in = builtIn) {
                    langYaml = YamlConfiguration.loadConfiguration(
                            new InputStreamReader(in, StandardCharsets.UTF_8));
                } catch (IOException e) {
                    plugin.getLogger().warning("关闭内置语言文件输入流时出错: " + e.getMessage());
                }
            } else {
                // 5. 内置也不存在，WARN 并回退到默认语言
                plugin.getLogger().warning(String.format(
                        "语言文件 '%s.yml' 未找到（自定义: %s, 内置: %s），已回退到默认语言 '%s.yml'",
                        effectiveLanguage, customLangFile.getAbsolutePath(),
                        "jar:lang/" + effectiveLanguage + ".yml", DEFAULT_LANGUAGE));
                InputStream fallback = plugin.getResource("lang/" + DEFAULT_LANGUAGE + ".yml");
                if (fallback != null) {
                    try (InputStream in = fallback) {
                        langYaml = YamlConfiguration.loadConfiguration(
                                new InputStreamReader(in, StandardCharsets.UTF_8));
                    } catch (IOException e) {
                        plugin.getLogger().warning("关闭回退语言文件输入流时出错: " + e.getMessage());
                    }
                } else {
                    // 极端情况：连默认语言都不存在
                    langYaml = new YamlConfiguration();
                }
            }
        }

        // 6. 始终将内置 zh_CN 设为 defaults（用于补全缺失翻译）
        InputStream defaultResource = plugin.getResource("lang/" + DEFAULT_LANGUAGE + ".yml");
        if (defaultResource != null) {
            try (InputStream in = defaultResource) {
                YamlConfiguration builtInDefaults = YamlConfiguration.loadConfiguration(
                        new InputStreamReader(in, StandardCharsets.UTF_8));
                langYaml.setDefaults(builtInDefaults);
            } catch (IOException e) {
                plugin.getLogger().warning("关闭默认语言文件输入流时出错: " + e.getMessage());
            }
        }
    }

    /**
     * 根据键获取消息模板。
     *
     * @param key 消息键
     * @return 消息模板字符串，未找到时返回空字符串
     */
    @Contract(pure = true)
    public @NotNull String getMessage(@NotNull String key) {
        return langYaml.getString(key, "[Missing: " + key + "]");
    }

    /**
     * 获取当前语言标识。
     *
     * @return 语言标识字符串
     */
    @Contract(pure = true)
    public @NotNull String getLanguage() {
        return language;
    }

    /**
     * 校验并清理语言代码，防止路径遍历。
     * <p>
     * 仅允许字母、数字、下划线和连字符。非法输入回退到默认语言。
     *
     * @param language 原始语言代码
     * @return 清理后的安全语言代码
     */
    @Contract(pure = true)
    private @NotNull String sanitizeLanguage(@NotNull String language) {
        if (language.matches("^[a-zA-Z0-9_-]+$")) {
            return language;
        }
        return DEFAULT_LANGUAGE;
    }
}
