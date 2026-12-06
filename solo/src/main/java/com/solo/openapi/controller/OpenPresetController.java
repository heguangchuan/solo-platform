package com.solo.openapi.controller;

import com.solo.gb28181.entity.GbDeviceChannel;
import com.solo.gb28181.entity.GbPtzPreset;
import com.solo.gb28181.service.GbPtzPresetService;
import com.solo.openapi.auth.RequireScope;
import com.solo.openapi.constant.OpenApiConstants;
import com.solo.openapi.constant.OpenApiErrorCode;
import com.solo.openapi.exception.OpenApiException;
import com.solo.openapi.request.OpenPresetRequest;
import com.solo.openapi.service.OpenCatalogService;
import com.solo.openapi.support.OpenApiContextHolder;
import com.solo.openapi.web.OpenApiResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "开放API-预置位", description = "预置位查询与调用")
@RestController
@RequestMapping("/open-api/v1/ptz/preset")
@RequiredArgsConstructor
public class OpenPresetController {

    private final GbPtzPresetService presetService;
    private final OpenCatalogService catalogService;

    @Operation(summary = "列出预置位")
    @RequireScope(value = OpenApiConstants.SCOPE_PTZ_CTRL, name = OpenApiConstants.SCOPE_NAME_PTZ_CTRL)
    @PostMapping("/list")
    public OpenApiResult<List<GbPtzPreset>> list(@Valid @RequestBody OpenPresetRequest req, HttpServletRequest request) {
        return OpenApiResult.success(presetService.listByChannel(resolveDbId(req)),
                OpenApiContextHolder.requestId(request));
    }

    @Operation(summary = "保存预置位")
    @RequireScope(value = OpenApiConstants.SCOPE_PTZ_CTRL, name = OpenApiConstants.SCOPE_NAME_PTZ_CTRL)
    @PostMapping("/save")
    public OpenApiResult<Void> save(@Valid @RequestBody OpenPresetRequest req, HttpServletRequest request) {
        if (req.getPresetId() == null || req.getPresetId() < 1 || req.getPresetId() > 255) {
            throw new OpenApiException(OpenApiErrorCode.PARAM_INVALID, "presetId 取值范围 1-255");
        }
        GbPtzPreset preset = new GbPtzPreset();
        preset.setChannelDbId(resolveDbId(req));
        preset.setPresetId(req.getPresetId());
        preset.setName(req.getName() != null && !req.getName().isBlank()
                ? req.getName() : "预置位" + req.getPresetId());
        presetService.savePreset(preset);
        return OpenApiResult.success(null, OpenApiContextHolder.requestId(request));
    }

    @Operation(summary = "删除预置位")
    @RequireScope(value = OpenApiConstants.SCOPE_PTZ_CTRL, name = OpenApiConstants.SCOPE_NAME_PTZ_CTRL)
    @PostMapping("/delete")
    public OpenApiResult<Void> delete(@Valid @RequestBody OpenPresetRequest req, HttpServletRequest request) {
        presetService.deletePreset(requireId(req));
        return OpenApiResult.success(null, OpenApiContextHolder.requestId(request));
    }

    @Operation(summary = "调用预置位")
    @RequireScope(value = OpenApiConstants.SCOPE_PTZ_CTRL, name = OpenApiConstants.SCOPE_NAME_PTZ_CTRL)
    @PostMapping("/call")
    public OpenApiResult<Void> call(@Valid @RequestBody OpenPresetRequest req, HttpServletRequest request) {
        presetService.call(requireId(req));
        return OpenApiResult.success(null, OpenApiContextHolder.requestId(request));
    }

    @Operation(summary = "从设备同步预置位")
    @RequireScope(value = OpenApiConstants.SCOPE_PTZ_CTRL, name = OpenApiConstants.SCOPE_NAME_PTZ_CTRL)
    @PostMapping("/sync")
    public OpenApiResult<Void> sync(@Valid @RequestBody OpenPresetRequest req, HttpServletRequest request) {
        presetService.syncFromDevice(resolveDbId(req));
        return OpenApiResult.success(null, OpenApiContextHolder.requestId(request));
    }

    private Long resolveDbId(OpenPresetRequest req) {
        if (req.getDeviceId() == null || req.getDeviceId().isBlank()
                || req.getChannelId() == null || req.getChannelId().isBlank()) {
            throw new OpenApiException(OpenApiErrorCode.PARAM_INVALID, "deviceId 和 channelId 不能为空");
        }
        GbDeviceChannel channel = catalogService.resolveChannel(req.getDeviceId(), req.getChannelId());
        return channel.getId();
    }

    private Long requireId(OpenPresetRequest req) {
        if (req.getId() == null) {
            throw new OpenApiException(OpenApiErrorCode.PARAM_INVALID, "id 不能为空");
        }
        return req.getId();
    }
}
