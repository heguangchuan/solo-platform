package com.solo.openapi.support;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.solo.openapi.entity.OpenApp;
import com.solo.openapi.entity.OpenWebhookEvent;
import com.solo.openapi.mapper.OpenAppMapper;
import com.solo.openapi.mapper.OpenWebhookEventMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

// 每个订阅应用写一条 open_webhook_event，投递交给 OpenWebhookDelivery，这里只管入队。
@Slf4j
@Component
@RequiredArgsConstructor
public class OpenWebhookPublisher {

    private final OpenAppMapper appMapper;
    private final OpenWebhookEventMapper eventMapper;
    private final ObjectMapper objectMapper;
    private final OpenWebhookDelivery delivery;

    public void fanout(String eventType, Map<String, Object> data) {
        List<OpenApp> apps = appMapper.selectList(new LambdaQueryWrapper<OpenApp>()
                .eq(OpenApp::getStatus, 1)
                .isNotNull(OpenApp::getCallbackUrl)
                .ne(OpenApp::getCallbackUrl, ""));
        if (apps.isEmpty()) {
            return;
        }

        String eventId = UUID.randomUUID().toString();
        String payload;
        try {
            Map<String, Object> envelope = new LinkedHashMap<>();
            envelope.put("eventId", eventId);
            envelope.put("eventType", eventType);
            envelope.put("timestamp", System.currentTimeMillis() / 1000);
            envelope.put("data", data);
            payload = objectMapper.writeValueAsString(envelope);
        } catch (Exception e) {
            log.error("[Webhook] 事件序列化失败 eventType={}", eventType, e);
            return;
        }

        int written = 0;
        for (OpenApp app : apps) {
            if (!subscribed(app.getEventSubscriptions(), eventType)) {
                continue;
            }
            if (app.getExpireTime() != null && app.getExpireTime().isBefore(LocalDateTime.now())) {
                continue;
            }
            OpenWebhookEvent record = new OpenWebhookEvent();
            record.setEventId(eventId);
            record.setAppId(app.getId());
            record.setAppKey(app.getAppKey());
            record.setEventType(eventType);
            record.setPayload(payload);
            record.setCallbackUrl(app.getCallbackUrl());
            record.setStatus(OpenWebhookEvent.STATUS_PENDING);
            record.setRetryCount(0);
            record.setMaxRetry(5);
            record.setNextRetryTime(LocalDateTime.now());
            try {
                eventMapper.insert(record);
                written++;
                delivery.deliver(record);
            } catch (Exception e) {
                // 唯一键冲突就是重复事件，不往上抛
                log.warn("[Webhook] 事件入库失败 appKey={} eventId={} 忽略", app.getAppKey(), eventId, e);
            }
        }
        if (written > 0) {
            log.info("[Webhook] 事件已入队 eventType={} eventId={} apps={}", eventType, eventId, written);
        }
    }

    /** 逗号分隔的订阅列表是否包含该事件类型（旧版 device.online/offline 订阅已不再支持） */
    private boolean subscribed(String subscriptions, String eventType) {
        if (!StringUtils.hasText(subscriptions)) {
            return false;
        }
        return Arrays.stream(subscriptions.split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .anyMatch(eventType::equals);
    }
}
