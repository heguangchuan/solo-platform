package com.solo.openapi.support;

import com.solo.openapi.constant.OpenApiConstants;
import com.solo.openapi.response.OpenApiEventResponse;
import org.springframework.stereotype.Component;

import java.util.List;

// 只列已实现推送的事件，通道状态还没埋点就先不挂出来，免得勾了收不到。
@Component
public class OpenApiEventCatalog {

    private static final List<OpenApiEventResponse> EVENTS = List.of(
            new OpenApiEventResponse(
                    OpenApiConstants.EVENT_DEVICE_STATUS,
                    "设备状态",
                    "设备上线/下线/未注册；payload.data：deviceId（国标编码）、status（1在线 0离线 2未注册）、reason、occurredAt")
    );

    public List<OpenApiEventResponse> list() {
        return EVENTS;
    }
}
