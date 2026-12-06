package com.solo.openapi.controller;

import com.solo.gb28181.entity.GbDeviceChannel;
import com.solo.gb28181.entity.GbPtzCruise;
import com.solo.gb28181.entity.GbPtzCruisePoint;
import com.solo.gb28181.service.GbPtzCruiseService;
import com.solo.openapi.auth.RequireScope;
import com.solo.openapi.constant.OpenApiConstants;
import com.solo.openapi.constant.OpenApiErrorCode;
import com.solo.openapi.exception.OpenApiException;
import com.solo.openapi.request.OpenCruiseRequest;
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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Tag(name = "开放API-巡航", description = "巡航路线与巡航点管理")
@RestController
@RequestMapping("/open-api/v1/ptz/cruise")
@RequiredArgsConstructor
public class OpenCruiseController {

    private final GbPtzCruiseService cruiseService;
    private final OpenCatalogService catalogService;

    @Operation(summary = "列出巡航路线")
    @RequireScope(value = OpenApiConstants.SCOPE_PTZ_CTRL, name = OpenApiConstants.SCOPE_NAME_PTZ_CTRL)
    @PostMapping("/list")
    public OpenApiResult<List<GbPtzCruise>> list(@Valid @RequestBody OpenCruiseRequest req, HttpServletRequest request) {
        return OpenApiResult.success(cruiseService.listByChannel(resolveDbId(req)),
                OpenApiContextHolder.requestId(request));
    }

    @Operation(summary = "巡航详情（含巡航点）")
    @RequireScope(value = OpenApiConstants.SCOPE_PTZ_CTRL, name = OpenApiConstants.SCOPE_NAME_PTZ_CTRL)
    @PostMapping("/detail")
    public OpenApiResult<Map<String, Object>> detail(@Valid @RequestBody OpenCruiseRequest req, HttpServletRequest request) {
        Long id = requireId(req);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("cruise", cruiseService.getDetail(id));
        result.put("points", cruiseService.listPoints(id));
        return OpenApiResult.success(result, OpenApiContextHolder.requestId(request));
    }

    @Operation(summary = "新建巡航路线")
    @RequireScope(value = OpenApiConstants.SCOPE_PTZ_CTRL, name = OpenApiConstants.SCOPE_NAME_PTZ_CTRL)
    @PostMapping("/save")
    public OpenApiResult<Void> save(@Valid @RequestBody OpenCruiseRequest req, HttpServletRequest request) {
        if (req.getName() == null || req.getName().isBlank()) {
            throw new OpenApiException(OpenApiErrorCode.PARAM_INVALID, "name 不能为空");
        }
        GbPtzCruise cruise = new GbPtzCruise();
        cruise.setChannelDbId(resolveDbId(req));
        cruise.setName(req.getName());
        cruise.setSpeed(req.getSpeed());
        cruise.setStaySeconds(req.getStaySeconds());
        List<GbPtzCruisePoint> points = req.getPoints() == null ? List.of() : req.getPoints().stream().map(p -> {
            GbPtzCruisePoint point = new GbPtzCruisePoint();
            point.setPresetId(p.getPresetId());
            point.setStaySeconds(p.getStaySeconds());
            return point;
        }).toList();
        cruiseService.saveCruise(cruise, points);
        return OpenApiResult.success(null, OpenApiContextHolder.requestId(request));
    }

    @Operation(summary = "更新巡航路线")
    @RequireScope(value = OpenApiConstants.SCOPE_PTZ_CTRL, name = OpenApiConstants.SCOPE_NAME_PTZ_CTRL)
    @PostMapping("/update")
    public OpenApiResult<Void> update(@Valid @RequestBody OpenCruiseRequest req, HttpServletRequest request) {
        GbPtzCruise cruise = new GbPtzCruise();
        cruise.setId(requireId(req));
        cruise.setName(req.getName());
        cruise.setSpeed(req.getSpeed());
        cruise.setStaySeconds(req.getStaySeconds());
        cruiseService.updateCruise(cruise);
        return OpenApiResult.success(null, OpenApiContextHolder.requestId(request));
    }

    @Operation(summary = "删除巡航路线")
    @RequireScope(value = OpenApiConstants.SCOPE_PTZ_CTRL, name = OpenApiConstants.SCOPE_NAME_PTZ_CTRL)
    @PostMapping("/delete")
    public OpenApiResult<Void> delete(@Valid @RequestBody OpenCruiseRequest req, HttpServletRequest request) {
        cruiseService.deleteCruise(requireId(req));
        return OpenApiResult.success(null, OpenApiContextHolder.requestId(request));
    }

    @Operation(summary = "添加巡航点")
    @RequireScope(value = OpenApiConstants.SCOPE_PTZ_CTRL, name = OpenApiConstants.SCOPE_NAME_PTZ_CTRL)
    @PostMapping("/add-point")
    public OpenApiResult<Void> addPoint(@Valid @RequestBody OpenCruiseRequest req, HttpServletRequest request) {
        if (req.getPresetId() == null) {
            throw new OpenApiException(OpenApiErrorCode.PARAM_INVALID, "presetId 不能为空");
        }
        GbPtzCruisePoint point = new GbPtzCruisePoint();
        point.setPresetId(req.getPresetId());
        point.setStaySeconds(req.getStaySeconds());
        cruiseService.addPoint(requireId(req), point);
        return OpenApiResult.success(null, OpenApiContextHolder.requestId(request));
    }

    @Operation(summary = "删除巡航点")
    @RequireScope(value = OpenApiConstants.SCOPE_PTZ_CTRL, name = OpenApiConstants.SCOPE_NAME_PTZ_CTRL)
    @PostMapping("/remove-point")
    public OpenApiResult<Void> removePoint(@Valid @RequestBody OpenCruiseRequest req, HttpServletRequest request) {
        if (req.getPresetId() == null) {
            throw new OpenApiException(OpenApiErrorCode.PARAM_INVALID, "presetId 不能为空");
        }
        cruiseService.removePoint(requireId(req), req.getPresetId());
        return OpenApiResult.success(null, OpenApiContextHolder.requestId(request));
    }

    @Operation(summary = "开始巡航")
    @RequireScope(value = OpenApiConstants.SCOPE_PTZ_CTRL, name = OpenApiConstants.SCOPE_NAME_PTZ_CTRL)
    @PostMapping("/start")
    public OpenApiResult<Void> start(@Valid @RequestBody OpenCruiseRequest req, HttpServletRequest request) {
        cruiseService.startCruise(requireId(req));
        return OpenApiResult.success(null, OpenApiContextHolder.requestId(request));
    }

    @Operation(summary = "停止巡航")
    @RequireScope(value = OpenApiConstants.SCOPE_PTZ_CTRL, name = OpenApiConstants.SCOPE_NAME_PTZ_CTRL)
    @PostMapping("/stop")
    public OpenApiResult<Void> stop(@Valid @RequestBody OpenCruiseRequest req, HttpServletRequest request) {
        cruiseService.stopCruise(requireId(req));
        return OpenApiResult.success(null, OpenApiContextHolder.requestId(request));
    }

    private Long resolveDbId(OpenCruiseRequest req) {
        if (req.getDeviceId() == null || req.getDeviceId().isBlank()
                || req.getChannelId() == null || req.getChannelId().isBlank()) {
            throw new OpenApiException(OpenApiErrorCode.PARAM_INVALID, "deviceId 和 channelId 不能为空");
        }
        GbDeviceChannel channel = catalogService.resolveChannel(req.getDeviceId(), req.getChannelId());
        return channel.getId();
    }

    private Long requireId(OpenCruiseRequest req) {
        if (req.getId() == null) {
            throw new OpenApiException(OpenApiErrorCode.PARAM_INVALID, "id 不能为空");
        }
        return req.getId();
    }
}
