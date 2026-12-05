package com.solo.gb28181.event.device;

import com.solo.openapi.constant.OpenApiConstants;
import com.solo.openapi.support.OpenWebhookPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

// 这里的异步只负责把状态事实转成 webhook 事件，不碰目录同步和 NOTIFY，
// 免得检测探活也触发一整套国标流程。
@Slf4j
@Component
@RequiredArgsConstructor
public class DeviceStatusChangedEventListener {

    private final OpenWebhookPublisher webhookPublisher;

    @Async("webhookEventExecutor")
    @EventListener
    public void onDeviceStatusChanged(DeviceStatusChangedEvent event) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("deviceId", event.getDeviceId());
        data.put("status", event.getStatus());
        data.put("reason", event.getReason());
        data.put("occurredAt", event.getOccurredAt().toString());
        webhookPublisher.fanout(OpenApiConstants.EVENT_DEVICE_STATUS, data);
    }
}
