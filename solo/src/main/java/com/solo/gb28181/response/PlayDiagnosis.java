package com.solo.gb28181.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;


/**
 * 点播失败诊断信息。
 * <p>点播链路长、状态不稳定（设备/下级平台在线状态可能滞后），仅靠前置 status 判断无法定位真实原因；
 * 本结构把失败阶段、SIP 响应、媒体流到达情况等转化为可执行的定位结论与排查建议，并附带链路 ID 便于抓包/查日志。</p>
 */
@Schema(description = "点播失败诊断")
@Data
public class PlayDiagnosis {

    /** 失败分类常量 */
    public static final String DEVICE_NOT_FOUND = "DEVICE_NOT_FOUND";
    public static final String DEVICE_OFFLINE = "DEVICE_OFFLINE";
    public static final String CHANNEL_NOT_FOUND = "CHANNEL_NOT_FOUND";
    public static final String CHANNEL_OFFLINE = "CHANNEL_OFFLINE";
    public static final String INVITING = "INVITING";
    public static final String INVITE_REJECTED = "INVITE_REJECTED";
    public static final String NO_RESPONSE = "NO_RESPONSE";
    /** INVITE 已 200 OK 但流未就绪：设备/下级平台未推流或推流不可达 */
    public static final String NO_STREAM = "NO_STREAM";
    /** RTP 端口长时间无数据 */
    public static final String RTP_NO_DATA = "RTP_NO_DATA";
    public static final String DEVICE_BYE = "DEVICE_BYE";
    public static final String MEDIA_SERVER = "MEDIA_SERVER";
    public static final String SIP_PROVIDER = "SIP_PROVIDER";
    public static final String INTERRUPTED = "INTERRUPTED";
    public static final String UNKNOWN = "UNKNOWN";

    @Schema(description = "失败分类")
    private String category;

    @Schema(description = "原因标题（简短，直接可读）")
    private String title;

    @Schema(description = "详细说明")
    private String detail;

    @Schema(description = "排查建议")
    private String advice;

    @Schema(description = "是否下级平台（200-214 中心/平台类国标编码）")
    private boolean lowerPlatform;

    @Schema(description = "下级平台显示名（含编码），非下级平台时为空")
    private String lowerPlatformName;

    @Schema(description = "链路追踪 ID（抓包 / 查日志用）")
    private Trace trace;

    @Schema(description = "链路追踪信息")
    @Data
    public static class Trace {
        private String requestId;
        private Integer sipStatus;
        @Schema(description = "设备国标编码")
        private String deviceId;
        @Schema(description = "通道国标编码")
        private String channelId;
        @Schema(description = "流 ID")
        private String streamId;
        @Schema(description = "SIP Call-ID")
        private String callId;
        @Schema(description = "RTP SSRC")
        private String ssrc;
        @Schema(description = "RTP 收流端口")
        private Integer rtpPort;
        @Schema(description = "流媒体节点 ID")
        private String mediaServerId;
        @Schema(description = "收流模式")
        private String transport;
        @Schema(description = "码流 token（空=主码流）")
        private String streamNumber;
    }
}
