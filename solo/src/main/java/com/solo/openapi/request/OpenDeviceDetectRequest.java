package com.solo.openapi.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

@Schema(description = "开放API设备状态检测请求")
@Data
public class OpenDeviceDetectRequest {

    @Schema(description = "设备国标 20 位 ID 列表")
    @NotEmpty(message = "设备编码列表不能为空")
    private List<@NotBlank(message = "设备编码不能为空") String> deviceCodes;
}
