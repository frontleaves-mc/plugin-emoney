package com.frontleaves.plugins.emoney.config;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.Contract;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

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
     * 若 {@code lang/} 目录不存在则自动创建，
     * 若目标语言文件不存在则从 jar 资源中释放默认文件。
     * 当指定语言文件释放失败时，回退到默认语言 {@code zh_CN}。
     */
    public void load() {
        File langDir = new File(plugin.getDataFolder(), "lang");
        if (!langDir.exists()) {
            langDir.mkdirs();
        }

        File langFile = new File(langDir, language + ".yml");
        if (!langFile.exists()) {
            extractDefaultLang(langDir, language);
        }

        langYaml = YamlConfiguration.loadConfiguration(langFile);

        // 始终从 jar 内置资源加载默认语言作为回退
        InputStream resource = plugin.getResource("lang/" + DEFAULT_LANGUAGE + ".yml");
        if (resource != null) {
            YamlConfiguration builtInDefaults = YamlConfiguration.loadConfiguration(
                    new InputStreamReader(resource, StandardCharsets.UTF_8));
            langYaml.setDefaults(builtInDefaults);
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
     * 从 jar 资源中释放指定语言的默认文件。
     *
     * @param langDir  语言文件目录
     * @param langName 语言名称（不含扩展名）
     */
    private void extractDefaultLang(@NotNull File langDir, @NotNull String langName) {
        String resourcePath = "lang/" + langName + ".yml";
        InputStream resource = plugin.getResource(resourcePath);
        if (resource != null) {
            File target = new File(langDir, langName + ".yml");
            try (InputStream in = resource) {
                Files.copy(in, target.toPath());
            } catch (Exception ignored) {
                // 释放失败时静默处理，后续加载会使用回退逻辑
            }
        }
    }
}
