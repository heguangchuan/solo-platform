package com.solo.openapi.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Schema(description = "开放API看守位设置请求")
@Data
public class OpenHomePositionRequest {

    @Schema(description = "设备国标 20 位 ID")
    @NotBlank(message = "设备国标ID不能为空")
    private String deviceId;

    @Schema(description = "通道国标 20 位 ID")
    @NotBlank(message = "通道国标ID不能为空")
    private String channelId;

    @Schema(description = "true=开启 / false=关闭")
    private boolean enabled;

    @Schema(description = "自动归位时间（秒），开启时用")
    private Integer resetTime;

    @Schema(description = "预置位编号 0-255，开启时用")
    private Integer presetIndex;
}
