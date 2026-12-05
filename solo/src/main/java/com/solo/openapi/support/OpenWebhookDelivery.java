package com.solo.openapi.support;

import com.solo.openapi.constant.OpenApiConstants;
import com.solo.openapi.entity.OpenApp;
import com.solo.openapi.entity.OpenWebhookEvent;
import com.solo.openapi.mapper.OpenAppMapper;
import com.solo.openapi.mapper.OpenWebhookEventMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.UUID;

// 事件入库后直接异步 POST，失败就标放弃，不再重试——重试交给消费方自己按 eventId 兜底。
@Slf4j
@Component
@RequiredArgsConstructor
public class OpenWebhookDelivery {

    private final OpenWebhookEventMapper eventMapper;
    private final OpenAppMapper appMapper;
    private final OpenApiCipher cipher;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    private final SecureRandom random = new SecureRandom();

    @Async("webhookDeliveryExecutor")
    public void deliver(OpenWebhookEvent event) {
        try {
            deliverOne(event);
        } catch (Exception e) {
            log.warn("[Webhook投递] 异常 eventId={} appKey={}", event.getEventId(), event.getAppKey(), e);
            markGiveUp(event, "投递异常: " + e.getMessage());
        }
    }

    private void deliverOne(OpenWebhookEvent event) {
        String url = event.getCallbackUrl();
        if (!StringUtils.hasText(url)) {
            markGiveUp(event, "回调地址为空");
            return;
        }

        OpenApp app = appMapper.selectFullById(event.getAppId());
        if (app == null || !StringUtils.hasText(app.getCallbackSecretCipher())) {
            markGiveUp(event, "应用或回调签名密钥不存在");
            return;
        }

        String secret = cipher.decrypt(app.getCallbackSecretCipher());
        String body = event.getPayload();
        String timestamp = String.valueOf(System.currentTimeMillis() / 1000);
        String nonce = freshNonce();

        URI uri;
        try {
            uri = URI.create(url);
        } catch (Exception e) {
            markGiveUp(event, "回调地址非法: " + e.getMessage());
            return;
        }

        String path = uri.getRawPath() == null ? "" : uri.getRawPath();
        String canonicalQuery = uri.getRawQuery() == null ? "" : uri.getRawQuery();
        String signString = OpenApiSigner.buildSignString(
                "POST", path, canonicalQuery, OpenApiSigner.sha256Hex(body), timestamp, nonce);
        String signature = OpenApiSigner.hmacSha256Hex(signString, secret);
        String requestId = UUID.randomUUID().toString();

        HttpRequest request;
        try {
            request = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json;charset=UTF-8")
                    .header(OpenApiConstants.HEADER_APP_KEY, event.getAppKey())
                    .header(OpenApiConstants.HEADER_TIMESTAMP, timestamp)
                    .header(OpenApiConstants.HEADER_NONCE, nonce)
                    .header(OpenApiConstants.HEADER_SIGN_ALG, OpenApiConstants.SIGN_ALG_HMAC_SHA256)
                    .header(OpenApiConstants.HEADER_SIGNATURE, signature)
                    .header(OpenApiConstants.HEADER_REQUEST_ID, requestId)
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                    .build();
        } catch (Exception e) {
            markGiveUp(event, "构造请求失败: " + e.getMessage());
            return;
        }

        try {
            HttpResponse<String> response = httpClient.send(
                    request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            int status = response.statusCode();
            if (status >= 200 && status < 300) {
                markSuccess(event);
                log.info("[Webhook投递] 成功 eventId={} appKey={} type={} status={}",
                        event.getEventId(), event.getAppKey(), event.getEventType(), status);
            } else {
                markGiveUp(event, "HTTP " + status + " " + abbreviate(response.body()));
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            markGiveUp(event, "投递被中断");
        } catch (Exception e) {
            markGiveUp(event, "投递失败: " + e.getMessage());
        }
    }

    private void markSuccess(OpenWebhookEvent event) {
        event.setStatus(OpenWebhookEvent.STATUS_SUCCESS);
        event.setLastError(null);
        event.setUpdateTime(LocalDateTime.now());
        eventMapper.updateById(event);
    }

    private void markGiveUp(OpenWebhookEvent event, String error) {
        event.setStatus(OpenWebhookEvent.STATUS_GIVE_UP);
        event.setLastError(abbreviate(error));
        event.setUpdateTime(LocalDateTime.now());
        eventMapper.updateById(event);
        log.error("[Webhook投递] 失败 eventId={} appKey={} reason={}",
                event.getEventId(), event.getAppKey(), abbreviate(error));
    }

    private static String abbreviate(String value) {
        if (value == null) {
            return "";
        }
        return value.length() <= 200 ? value : value.substring(0, 200) + "...";
    }

    private String freshNonce() {
        byte[] buf = new byte[16];
        random.nextBytes(buf);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(buf);
    }
}
