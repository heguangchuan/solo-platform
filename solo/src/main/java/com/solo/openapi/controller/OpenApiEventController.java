package com.solo.openapi.controller;

import com.solo.common.Result;
import com.solo.openapi.response.OpenApiEventResponse;
import com.solo.openapi.support.OpenApiEventCatalog;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 开放 API 事件目录，管理端订阅勾选使用 */
@Tag(name = "开放API 事件", description = "可订阅事件目录")
@RestController
@RequestMapping("/api/openapi/event")
@RequiredArgsConstructor
public class OpenApiEventController {

    private final OpenApiEventCatalog eventCatalog;

    @Operation(summary = "查询可订阅事件目录")
    @GetMapping("/list")
    public Result<List<OpenApiEventResponse>> list() {
        return Result.success(eventCatalog.list());
    }
}
