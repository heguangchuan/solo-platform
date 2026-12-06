package com.solo.openapi.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 开放 API 级联平台推送分组保存请求。
 *
 * <p>平台与父分组都用国标编码定位，编辑时用 groupCode 指定目标分组。</p>
 */
@Schema(description = "级联平台推送分组保存请求")
@Data
public class OpenCascadeGroupRequest {

    @Schema(description = "上级平台国标编码（20 位）")
    @NotBlank(message = "platformCode 不能为空")
    private String platformCode;

    @Schema(description = "目标分组国标编码，编辑时必填")
    private String groupCode;

    @Schema(description = "分组名称")
    @NotBlank(message = "分组名称不能为空")
    private String name;

    @Schema(description = "分组国标编码")
    @NotBlank(message = "分组编码不能为空")
    private String code;

    @Schema(description = "父分组国标编码，根节点传 0")
    private String parentCode;
}
