package com.solo.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 控制台前端产物定位。
 *
 * <p>IDE 运行的工作目录不固定（模块目录/仓库根均可），固定相对路径不可靠：
 * 显式配置 solo.console-dir 优先，否则从工作目录逐级向上自动发现 solo-console/dist（最多 4 级）。</p>
 */
@Slf4j
@Component
public class ConsoleFrontend {

    @Value("${solo.console-dir:}")
    private String consoleDir;

    private volatile Path cachedDist;

    /** 定位前端构建目录；找不到返回 null（此时只有 jar 内 classpath:/static 兜底） */
    public Path distDir() {
        Path cached = cachedDist;
        if (cached != null) {
            return cached;
        }
        Path found = locate();
        if (found != null) {
            cachedDist = found;
            log.info("[控制台前端] 使用外部构建目录: {}", found.toAbsolutePath());
        } else {
            log.warn("[控制台前端] 未找到外部前端产物（solo-console/dist），仅使用 jar 内 classpath:/static；"
                    + "本地开发请先执行 npm run build，或用 solo.console-dir 显式指定");
        }
        return found;
    }

    /** 读取 index.html：优先外部目录，其次 classpath:/static；都没有返回 null */
    public byte[] indexHtml() {
        Path dist = distDir();
        if (dist != null) {
            try {
                return Files.readAllBytes(dist.resolve("index.html"));
            } catch (IOException e) {
                log.warn("[控制台前端] 读取外部 index.html 失败: {}", e.getMessage());
            }
        }
        try (InputStream in = getClass().getClassLoader().getResourceAsStream("static/index.html")) {
            if (in != null) {
                return in.readAllBytes();
            }
        } catch (IOException e) {
            log.warn("[控制台前端] 读取内置 index.html 失败: {}", e.getMessage());
        }
        return null;
    }

    private Path locate() {
        if (StringUtils.hasText(consoleDir)) {
            Path explicit = Paths.get(consoleDir.trim());
            return isValidDist(explicit) ? explicit : null;
        }
        Path dir = Paths.get("").toAbsolutePath();
        for (int depth = 0; dir != null && depth < 4; depth++, dir = dir.getParent()) {
            Path candidate = dir.resolve("solo-console").resolve("dist");
            if (isValidDist(candidate)) {
                return candidate;
            }
        }
        return null;
    }

    private boolean isValidDist(Path candidate) {
        return Files.isDirectory(candidate) && Files.isRegularFile(candidate.resolve("index.html"));
    }
}
