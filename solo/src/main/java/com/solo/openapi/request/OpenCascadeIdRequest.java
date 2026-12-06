package com.solo.openapi.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 开放 API 级联平台通用定位请求。
 *
 * <p>跨系统只用国标编码定位：上级平台 serverGbId、分组 code、通道 channelId。
 * 数据库主键是各系统内部实现，不对外暴露、也不要求两边一致。</p>
 */
@Schema(description = "级联平台通用定位请求（按国标编码）")
@Data
public class OpenCascadeIdRequest {

    @Schema(description = "上级平台国标编码（20 位）")
    @NotBlank(message = "platformCode 不能为空")
    private String platformCode;

    @Schema(description = "推送分组国标编码，按接口要求必填")
    private String groupCode;

    @Schema(description = "通道国标编码，按接口要求必填")
    private String resourceCode;
}
