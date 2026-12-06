package com.solo.openapi.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

/**
 * 开放 API 批量挂载通道请求。平台、分组、通道全部用国标编码定位。
 */
@Schema(description = "级联平台批量挂载通道请求")
@Data
public class OpenCascadeShareSaveRequest {

    @Schema(description = "上级平台国标编码")
    @NotBlank(message = "platformCode 不能为空")
    private String platformCode;

    @Schema(description = "推送分组国标编码")
    @NotBlank(message = "groupCode 不能为空")
    private String groupCode;

    @Schema(description = "通道国标编码列表")
    @NotEmpty(message = "resourceCodes 不能为空")
    private List<String> resourceCodes;
}
