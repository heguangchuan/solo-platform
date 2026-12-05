package com.solo.gb28181.event.device;

import lombok.Getter;
import org.springframework.context.ApplicationEvent;

import java.time.LocalDateTime;

// 不复用 DeviceOnlineEvent/DeviceOfflineEvent：那两个会带出目录同步和上级 NOTIFY，
// webhook 只要状态事实本身，用 status 取值区分在线/离线/未注册。
@Getter
public class DeviceStatusChangedEvent extends ApplicationEvent {

    private final String deviceId;

    /** 1在线 0离线 2未注册 */
    private final int status;

    /** register / keepalive / detect / detect-timeout / 主动注销 / 心跳超时 */
    private final String reason;

    private final LocalDateTime occurredAt;

    public DeviceStatusChangedEvent(Object source, String deviceId, int status, String reason) {
        super(source);
        this.deviceId = deviceId;
        this.status = status;
        this.reason = reason;
        this.occurredAt = LocalDateTime.now();
    }
}
