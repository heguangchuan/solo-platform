package com.solo.config;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;


@Configuration
@RequiredArgsConstructor
public class WebMvcConfig implements WebMvcConfigurer {

    private final JwtInterceptor jwtInterceptor;
    private final XssStringArgumentResolver xssStringArgumentResolver;
    private final ConsoleFrontend consoleFrontend;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(jwtInterceptor)
                // 只拦平台 API；控制台前端静态资源与 SPA 路由不要求登录
                .addPathPatterns("/api/**")
                .excludePathPatterns(
                        "/api/auth/login",
                        "/api/auth/refresh",
                        // ZLMediaKit hook 由 ZLM 主动调用，无 JWT，使用 secret 自鉴权
                        "/api/hook/**",
                        // 录像文件代理：由签名 token 鉴权，浏览器 <video> 无法带 Authorization
                        "/api/record-file/**");
    }

    /**
     * 控制台前端托管：优先伺服外部构建目录（本地开发，npm run build 后刷新即可），
     * 找不到时回落 jar 内 classpath:/static（frontend-maven-plugin 打包产物）。
     * 资源位置沿用 Spring Boot 默认的四个目录，保证 knife4j 的 doc.html、webjars 不受影响。
     */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        List<String> rootLocations = new ArrayList<>(List.of(
                "classpath:/META-INF/resources/",
                "classpath:/resources/",
                "classpath:/static/",
                "classpath:/public/"));
        List<String> assetLocations = new ArrayList<>(List.of("classpath:/static/assets/"));

        var dist = consoleFrontend.distDir();
        if (dist != null) {
            String external = dist.toAbsolutePath().toString().replace('\\', '/') + "/";
            // 外部目录放前面，命中即用
            rootLocations.add(0, "file:" + external);
            assetLocations.add(0, "file:" + external + "assets/");
        }

        // 带 hash 的静态产物，可长缓存
        registry.addResourceHandler("/assets/**")
                .addResourceLocations(assetLocations.toArray(String[]::new))
                .setCacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic());

        registry.addResourceHandler("/**")
                .addResourceLocations(rootLocations.toArray(String[]::new))
                .resourceChain(true)
                .addResolver(new SpaFallbackResolver());
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(xssStringArgumentResolver);
    }

    /**
     * SPA history 路由回落：请求的文件不存在且路径不含扩展名时返回 index.html，
     * 刷新 /login、/devices 等子路由不再 404。API 与带扩展名的静态资源 404 保持原语义。
     */
    private static class SpaFallbackResolver extends PathResourceResolver {

        @Override
        protected Resource getResource(String resourcePath, Resource location) throws IOException {
            Resource requested = location.createRelative(resourcePath);
            if (requested.exists() && requested.isReadable()) {
                return requested;
            }
            if (isSpaRoute(resourcePath)) {
                Resource index = location.createRelative("index.html");
                if (index.exists() && index.isReadable()) {
                    return index;
                }
            }
            return null;
        }

        private boolean isSpaRoute(String resourcePath) {
            if (!resourcePath.isBlank() && resourcePath.contains(".")) {
                return false;
            }
            // API 与开放 API 的 404 不回落页面
            return !resourcePath.startsWith("api/") && !resourcePath.startsWith("open-api/");
        }
    }
}
