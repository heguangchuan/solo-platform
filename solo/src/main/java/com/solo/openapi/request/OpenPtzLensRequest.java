package com.solo.openapi.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Schema(description = "开放API聚焦/光圈控制请求")
@Data
public class OpenPtzLensRequest {

    @Schema(description = "设备国标 20 位 ID")
    @NotBlank(message = "设备国标ID不能为空")
    private String deviceId;

    @Schema(description = "通道国标 20 位 ID")
    @NotBlank(message = "通道国标ID不能为空")
    private String channelId;

    @Schema(description = "聚焦：near/far/stop；光圈：open/close/stop")
    @NotBlank(message = "方向不能为空")
    private String direction;

    @Schema(description = "速度 0-15，默认 5")
    private Integer speed = 5;
}
