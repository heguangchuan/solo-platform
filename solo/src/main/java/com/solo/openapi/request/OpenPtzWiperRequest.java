package com.solo.openapi.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Schema(description = "开放API雨刷控制请求")
@Data
public class OpenPtzWiperRequest {

    @Schema(description = "设备国标 20 位 ID")
    @NotBlank(message = "设备国标ID不能为空")
    private String deviceId;

    @Schema(description = "通道国标 20 位 ID")
    @NotBlank(message = "通道国标ID不能为空")
    private String channelId;

    @Schema(description = "动作：on=开 / off=关")
    @NotBlank(message = "雨刷动作不能为空")
    private String action;
}
