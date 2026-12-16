package com.solo.openapi.auth;

import java.lang.annotation.*;

/**
 * 开放 API 接口所需 Scope。标注在 Controller 方法/类上，由 {@link OpenApiScopeInterceptor} 校验。
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequireScope {

    /** 需要的 scope 编码（满足其一即可），直接写字面量，如 device:detail */
    String[] value();

    /** 权限项展示名称，如「详情」，留空时回退为 scope 编码 */
    String name() default "";

    /** 权限分组名称，如「设备权限」，管理端按此分组展示 */
    String group() default "";
}
