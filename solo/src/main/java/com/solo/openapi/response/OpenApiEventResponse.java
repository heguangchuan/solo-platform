package com.solo.openapi.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/** 可订阅的开放 API 事件类型，供管理端渲染勾选框 */
@Data
@Schema(description = "可订阅事件")
public class OpenApiEventResponse {

    @Schema(description = "事件类型编码，存应用 eventSubscriptions 字段")
    private String code;

    @Schema(description = "展示名称")
    private String name;

    @Schema(description = "说明")
    private String description;

    public OpenApiEventResponse() {
    }

    public OpenApiEventResponse(String code, String name, String description) {
        this.code = code;
        this.name = name;
        this.description = description;
    }
}
