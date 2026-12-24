package com.solo.openapi.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 开放 API：按设备批量返回通道状态。只含编码与状态两个轻量字段，
 * 供三方（如 matrix）全量对齐通道状态，避免返回整实体撑大响应。
 */
@Schema(description = "按设备批量查询的通道状态列表")
@Data
public class OpenDeviceChannelsResponse {

    @Schema(description = "设备国标 ID（GB 码）")
    private String deviceId;

    @Schema(description = "该设备下的通道状态列表")
    private List<Item> channels = new ArrayList<>();

    @Schema(description = "通道状态项")
    @Data
    public static class Item {

        @Schema(description = "通道国标 ID（GB 码）")
        private String channelId;

        @Schema(description = "在线状态（ON 在线 / OFF 离线 / UNREGISTERED 未注册）")
        private String status;

        public Item(String channelId, String status) {
            this.channelId = channelId;
            this.status = status;
        }
    }
}
