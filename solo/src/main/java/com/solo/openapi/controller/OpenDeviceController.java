package com.solo.openapi.controller;

import com.solo.gb28181.entity.GbDevice;
import com.solo.gb28181.response.GbDeviceDetectResponse;
import com.solo.gb28181.service.GbDeviceService;
import com.solo.openapi.auth.RequireScope;
import com.solo.openapi.constant.OpenApiConstants;
import com.solo.openapi.request.OpenDeviceDetectRequest;
import com.solo.openapi.service.OpenCatalogService;
import com.solo.openapi.support.OpenApiContextHolder;
import com.solo.openapi.web.OpenApiResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 开放 API 设备目录与状态检测。三方已自行维护国标编码，这里按编码查详情与发起检测，不提供分页与增删改。
 */
@Tag(name = "开放API-设备目录", description = "按国标编码查询设备与通道详情，发起设备状态检测")
@RestController
@RequestMapping("/open-api/v1/device")
@RequiredArgsConstructor
public class OpenDeviceController {

    private final OpenCatalogService catalogService;
    private final GbDeviceService deviceService;

    @Operation(summary = "设备详情")
    @RequireScope(value = OpenApiConstants.SCOPE_DEVICE_READ, name = OpenApiConstants.SCOPE_NAME_DEVICE_READ)
    @GetMapping("/{deviceId}")
    public OpenApiResult<GbDevice> device(@PathVariable String deviceId, HttpServletRequest request) {
        return OpenApiResult.success(catalogService.deviceDetail(deviceId),
                OpenApiContextHolder.requestId(request));
    }

    @Operation(summary = "设备状态检测")
    @RequireScope(value = OpenApiConstants.SCOPE_DEVICE_WRITE, name = OpenApiConstants.SCOPE_NAME_DEVICE_WRITE)
    @PostMapping("/detect")
    public OpenApiResult<GbDeviceDetectResponse> detect(@Valid @RequestBody OpenDeviceDetectRequest req,
                                                        HttpServletRequest request) {
        List<Long> deviceIds = catalogService.resolveDeviceIds(req.getDeviceCodes());
        return OpenApiResult.success(deviceService.detectBatch(deviceIds),
                OpenApiContextHolder.requestId(request));
    }
}
