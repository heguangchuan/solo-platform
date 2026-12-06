package com.solo.openapi.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Schema(description = "开放API拉框缩放请求，坐标均为视频画面像素")
@Data
public class OpenDragZoomRequest {

    @Schema(description = "设备国标 20 位 ID")
    @NotBlank(message = "设备国标ID不能为空")
    private String deviceId;

    @Schema(description = "通道国标 20 位 ID")
    @NotBlank(message = "通道国标ID不能为空")
    private String channelId;

    @Schema(description = "方向：in=放大 out=缩小")
    @NotBlank(message = "拉框方向不能为空")
    private String action;

    @Schema(description = "播放窗口纵向像素")
    @Min(value = 1, message = "length 必须大于 0")
    private int length;

    @Schema(description = "播放窗口横向像素")
    @Min(value = 1, message = "width 必须大于 0")
    private int width;

    @Schema(description = "拉框中心横轴像素")
    @Min(value = 0, message = "midPointX 不能为负")
    private int midPointX;

    @Schema(description = "拉框中心纵轴像素")
    @Min(value = 0, message = "midPointY 不能为负")
    private int midPointY;

    @Schema(description = "拉框纵向像素")
    @Min(value = 0, message = "lengthX 不能为负")
    private int lengthX;

    @Schema(description = "拉框横向像素")
    @Min(value = 0, message = "lengthY 不能为负")
    private int lengthY;
}
