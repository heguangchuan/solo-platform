package com.solo.openapi.controller;

import com.solo.gb28181.entity.GbDeviceChannel;
import com.solo.gb28181.request.PlayStartRequest;
import com.solo.gb28181.request.PlayStopRequest;
import com.solo.gb28181.response.PlayResultResponse;
import com.solo.gb28181.service.GbPlayService;
import com.solo.gb28181.support.GbPlayUrlSigner;
import com.solo.media.support.ViewActor;
import com.solo.media.support.ViewTokenSigner;
import com.solo.openapi.auth.OpenAppContext;
import com.solo.openapi.auth.RequireScope;
import com.solo.openapi.constant.OpenApiErrorCode;
import com.solo.openapi.exception.OpenApiException;
import com.solo.openapi.service.OpenCatalogService;
import com.solo.openapi.support.OpenApiContextHolder;
import com.solo.openapi.web.OpenApiResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 开放 API 通道能力：按国标编码查询通道详情，以及通道实时点播。
 * 通道编码仅在设备内唯一，跨设备重码时需带 deviceId 消歧。
 */
@Tag(name = "开放API-通道", description = "按国标编码查询通道详情，发起实时点播")
@RestController
@RequestMapping("/open-api/v1/channel")
@RequiredArgsConstructor
public class OpenChannelController {

    private final OpenCatalogService catalogService;
    private final GbPlayService playService;
    private final ViewTokenSigner viewTokenSigner;

    @Operation(summary = "通道详情")
    @RequireScope(value = "channel:detail", name = "详情", group = "通道权限")
    @GetMapping("/{channelId}")
    public OpenApiResult<GbDeviceChannel> channel(@PathVariable String channelId,
                                                  @RequestParam(required = false) String deviceId,
                                                  HttpServletRequest request) {
        return OpenApiResult.success(catalogService.channelDetail(channelId, deviceId),
                OpenApiContextHolder.requestId(request));
    }

    @Operation(summary = "开始点播")
    @RequireScope(value = "channel:play", name = "点播", group = "通道权限")
    @PostMapping("/play/start")
    public OpenApiResult<PlayResultResponse> playStart(@RequestBody PlayStartRequest req, HttpServletRequest request) {
        ViewActor actor = openAppActor(request);
        // 三方可能传推送码，统一定位到真实通道后再点播
        GbDeviceChannel channel = catalogService.resolveChannel(req.getDeviceId(), req.getChannelId());
        req.setDeviceId(channel.getDeviceId());
        req.setChannelId(channel.getChannelId());
        PlayResultResponse vo = playService.start(req);
        GbPlayUrlSigner.sign(vo, actor, viewTokenSigner);
        return OpenApiResult.success(vo, OpenApiContextHolder.requestId(request));
    }

    @Operation(summary = "停止点播")
    @RequireScope(value = "channel:play", name = "点播", group = "通道权限")
    @PostMapping("/play/stop")
    public OpenApiResult<Void> playStop(@RequestBody PlayStopRequest req, HttpServletRequest request) {
        playService.stop(req);
        return OpenApiResult.success(null, OpenApiContextHolder.requestId(request));
    }

    private ViewActor openAppActor(HttpServletRequest request) {
        OpenAppContext ctx = OpenApiContextHolder.get(request);
        if (ctx == null) {
            throw new OpenApiException(OpenApiErrorCode.MISSING_CREDENTIAL, "缺少开放应用播放授权身份");
        }
        return ViewActor.openApp(ctx.getAppId(), ctx.getAppName());
    }
}
