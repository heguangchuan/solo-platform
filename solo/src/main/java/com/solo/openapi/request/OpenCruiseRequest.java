package com.solo.openapi.request;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

@Schema(description = "开放API巡航路线请求。列表用 deviceId+channelId，其余用 id")
@Data
public class OpenCruiseRequest {

    @Schema(description = "设备国标 20 位 ID")
    private String deviceId;

    @Schema(description = "通道国标 20 位 ID")
    private String channelId;

    @Schema(description = "巡航路线主键 ID")
    private Long id;

    @Schema(description = "巡航路线名称，新建时用")
    private String name;

    @Schema(description = "巡航速度 1-255")
    private Integer speed;

    @Schema(description = "每个预置位默认停留秒数")
    private Integer staySeconds;

    @Schema(description = "巡航点，新建时用")
    private List<Point> points;

    @Schema(description = "巡航点预置位编号，加/删点时用")
    private Integer presetId;

    @Schema(description = "巡航点")
    @Data
    public static class Point {

        @Schema(description = "预置位编号")
        private Integer presetId;

        @Schema(description = "停留秒数，留空用路线默认值")
        private Integer staySeconds;
    }
}
