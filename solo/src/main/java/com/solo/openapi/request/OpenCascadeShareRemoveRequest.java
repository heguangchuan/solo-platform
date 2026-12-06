package com.solo.openapi.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 开放 API 卸载单个共享通道请求，全部用国标编码定位。
 */
@Schema(description = "级联平台卸载通道请求")
@Data
public class OpenCascadeShareRemoveRequest {

    @Schema(description = "上级平台国标编码")
    @NotBlank(message = "platformCode 不能为空")
    private String platformCode;

    @Schema(description = "推送分组国标编码")
    @NotBlank(message = "groupCode 不能为空")
    private String groupCode;

    @Schema(description = "通道国标编码")
    @NotBlank(message = "resourceCode 不能为空")
    private String resourceCode;
}
