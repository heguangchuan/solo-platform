package com.solo.openapi.request;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Schema(description = "开放API预置位请求。列表/保存/同步用 deviceId+channelId，调用/删除用 id")
@Data
public class OpenPresetRequest {

    @Schema(description = "设备国标 20 位 ID")
    private String deviceId;

    @Schema(description = "通道国标 20 位 ID")
    private String channelId;

    @Schema(description = "预置位主键 ID，调用/删除时用")
    private Long id;

    @Schema(description = "预置位编号（设备侧，从 1 开始），保存时用")
    private Integer presetId;

    @Schema(description = "预置位名称，保存时可空（后端生成）")
    private String name;
}
