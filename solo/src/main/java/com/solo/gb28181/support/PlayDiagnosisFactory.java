package com.solo.gb28181.support;

import com.solo.gb28181.entity.GbDevice;
import com.solo.gb28181.entity.GbDeviceChannel;
import com.solo.gb28181.entity.GbInviteSession;
import com.solo.gb28181.response.PlayDiagnosis;
import com.solo.gb28181.utils.SipUtils;
import lombok.extern.slf4j.Slf4j;

import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 点播失败诊断构造器。
 * <p>把点播链路各阶段的失败（前置校验、SIP INVITE 拒绝、等待流就绪超时、RTP 无数据、设备 BYE 等）
 * 转成「精确原因 + 排查建议 + 链路 ID」的结构化结论。设备与下级平台在库里不再区分（source 统一 REGISTER），
 * 因此用国标编码类型码（200-214 为中心/平台类）判定下级平台，文案上明确点出「下级平台」。</p>
 */
@Slf4j
public final class PlayDiagnosisFactory {

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private PlayDiagnosisFactory() {}

    /** 是否下级平台：20 位国标编码类型码 200-214 为中心/平台类（与 Catalog 目录分流一致） */
    public static boolean isLowerPlatform(String gbId) {
        int type = SipUtils.getTypeCodeFromGbCode(gbId);
        return type >= 200 && type <= 214;
    }

    private static String peerLabel(GbDevice device) {
        if (device == null) return "对端";
        return isLowerPlatform(device.getDeviceId()) ? "下级平台" : "设备";
    }

    private static String peerName(GbDevice device, String fallbackId) {
        if (device == null) return fallbackId;
        String name = device.getName() != null && !device.getName().isBlank()
                ? device.getName()
                : device.getReportName();
        return (name != null && !name.isBlank() ? name + " " : "") + "(" + device.getDeviceId() + ")";
    }

    private static PlayDiagnosis.Trace trace(String deviceId, String channelId, GbInviteSession session) {
        PlayDiagnosis.Trace t = new PlayDiagnosis.Trace();
        t.setDeviceId(deviceId);
        t.setChannelId(channelId);
        if (session != null) {
            t.setStreamId(session.getStreamId());
            t.setCallId(session.getCallId());
            t.setSsrc(session.getSsrc());
            t.setRtpPort(session.getRtpPort());
            t.setMediaServerId(session.getServerId());
            t.setTransport(session.getTransport());
            t.setStreamNumber(session.getStreamNumber());
        }
        return t;
    }

    private static PlayDiagnosis build(
            String category, String title, String detail, List<String> advice,
            GbDevice device, String deviceId, String channelId, GbInviteSession session) {
        PlayDiagnosis d = new PlayDiagnosis();
        d.setCategory(category);
        d.setTitle(title);
        d.setDetail(detail);
        d.setAdvice(advice);
        boolean lower = isLowerPlatform(deviceId);
        d.setLowerPlatform(lower);
        d.setLowerPlatformName(lower ? peerName(device, deviceId) : null);
        d.setTrace(trace(deviceId, channelId, session));
        return d;
    }

    public static PlayDiagnosis deviceNotFound(String deviceId, String channelId) {
        return build(PlayDiagnosis.DEVICE_NOT_FOUND,
                "设备不存在或未注册",
                "本平台找不到国标编码为 " + deviceId + " 的设备记录，可能是设备已被删除或尚未注册上来。",
                List.of(
                        "在「设备管理」中确认该设备是否存在、是否在线",
                        "若刚删除后重建，请等设备重新 REGISTER 并同步目录后再点播",
                        "核对通道所属设备的国标编码是否正确"),
                null, deviceId, channelId, null);
    }

    public static PlayDiagnosis deviceOffline(GbDevice device, String deviceId, String channelId) {
        String label = peerLabel(device);
        String last = device != null && device.getKeepaliveTime() != null
                ? "最近心跳 " + device.getKeepaliveTime().format(TIME_FMT) + "。"
                : "无心跳记录。";
        String detail = label + " " + peerName(device, deviceId) + " 当前状态为离线/未注册，" + last
                + "点播前置校验未通过（在线状态由 SIP 注册/心跳驱动，存在最多一个心跳周期的滞后）。";
        List<String> advice = isLowerPlatform(deviceId)
                ? List.of(
                        "检查下级平台是否在线、与本平台的 SIP 链路（REGISTER / 心跳）是否正常",
                        "若下级平台刚恢复，稍等一个心跳周期后刷新设备列表再点播",
                        "在下级平台侧确认该通道是否已向上级共享/目录已上报")
                : List.of(
                        "检查设备电源、网络连通性及 SIP 注册状态",
                        "核对设备心跳周期，确认是否因网络抖动被判离线",
                        "若设备实际在线，刷新设备列表待状态恢复后重试");
        return build(PlayDiagnosis.DEVICE_OFFLINE, label + "离线，无法点播",
                detail, advice, device, deviceId, channelId, null);
    }

    public static PlayDiagnosis channelNotFound(GbDevice device, String deviceId, String channelId) {
        return build(PlayDiagnosis.CHANNEL_NOT_FOUND,
                "通道不存在或目录未同步",
                "在设备 " + peerName(device, deviceId) + " 下找不到通道 " + channelId + "，通常目录尚未同步或被清理。",
                List.of(
                        "在「设备管理」对该设备执行「目录同步」后重试",
                        "核对通道国标编码是否正确、是否属于该设备",
                        isLowerPlatform(deviceId)
                                ? "在下级平台侧确认该通道目录已上报且已共享给本平台"
                                : "确认设备端该通道已启用且允许被点播"),
                device, deviceId, channelId, null);
    }

    public static PlayDiagnosis channelOffline(GbDevice device, GbDeviceChannel channel,
                                               String deviceId, String channelId) {
        String label = peerLabel(device);
        String detail = label + " " + peerName(device, deviceId) + " 下通道 " + channelId
                + " 当前状态为 " + (channel == null || channel.getStatus() == null ? "未知" : channel.getStatus())
                + "，非 ON 在线态，无法点播。";
        List<String> advice = isLowerPlatform(deviceId)
                ? List.of(
                        "在下级平台侧确认该通道对应的前端设备在线、可被下级平台取流",
                        "重新同步目录刷新通道状态，再尝试点播",
                        "检查下级平台是否对该通道做了级联共享")
                : List.of(
                        "检查设备端该通道是否在线、是否被其他平台占用",
                        "在「设备管理」执行目录同步刷新通道状态",
                        "若刚恢复，稍后重试");
        return build(PlayDiagnosis.CHANNEL_OFFLINE, "通道离线，无法点播",
                detail, advice, device, deviceId, channelId, null);
    }

    public static PlayDiagnosis inviting(GbDevice device, String deviceId, String channelId, GbInviteSession session) {
        return build(PlayDiagnosis.INVITING,
                "该通道正在点播中，请稍后重试",
                "同一通道同一码流已有进行中的 INVITE 邀请（流ID " + (session == null ? "-" : session.getStreamId())
                        + "），为避免重复拉流已拦截本次请求。",
                List.of("等待 2~5 秒后重试", "若长时间卡在邀请中，可在播放器点击「停止」后重新点播"),
                device, deviceId, channelId, session);
    }

    public static PlayDiagnosis rtpPortFail(GbDevice device, String deviceId, String channelId, String reason) {
        return build(PlayDiagnosis.MEDIA_SERVER,
                "申请 RTP 收流端口失败",
                "流媒体节点未能为该通道分配收流端口：" + reason,
                List.of(
                        "检查流媒体节点（ZLM）是否在线、HTTP API 是否可达",
                        "检查节点 RTP 端口段是否耗尽或被占用",
                        "在系统「流媒体服务」中确认节点状态后重试"),
                device, deviceId, channelId, null);
    }

    public static PlayDiagnosis sipProviderFail(GbDevice device, String deviceId, String channelId) {
        return build(PlayDiagnosis.SIP_PROVIDER,
                "SIP 服务未就绪",
                "本平台 SIP Provider 尚未就绪，无法构造 OUT INVITE。",
                List.of("确认 GB28181 SIP 服务已启动并完成绑定", "稍后重试；若持续出现请查看服务端启动日志"),
                device, deviceId, channelId, null);
    }

    public static PlayDiagnosis inviteRejected(GbDevice device, String deviceId, String channelId,
                                               int status, GbInviteSession session) {
        String label = peerLabel(device);
        String name = peerName(device, deviceId);
        String statusText = sipStatusMeaning(status);
        String detail = label + " " + name + " 拒绝了点播 INVITE（SIP 状态码 " + status + "：" + statusText + "）。";
        List<String> advice = sipStatusAdvice(status, isLowerPlatform(deviceId));
        return build(PlayDiagnosis.INVITE_REJECTED,
                "点播被拒绝（SIP " + status + "）",
                detail, advice, device, deviceId, channelId, session);
    }

    public static PlayDiagnosis inviteException(GbDevice device, String deviceId, String channelId,
                                                String reason, GbInviteSession session) {
        return build(PlayDiagnosis.INVITE_REJECTED,
                "发起点播异常",
                "向 " + peerLabel(device) + " " + peerName(device, deviceId) + " 发送 INVITE 时发生异常：" + reason,
                List.of(
                        "检查 " + peerLabel(device) + " 网络可达性与 SIP 监听端口",
                        "查看服务端日志中 Call-ID 对应的 INVITE 异常详情",
                        "若网络波动，稍后重试"),
                device, deviceId, channelId, session);
    }

    /** INVITE 已应答但流未就绪（等待 on_stream_changed 超时）→ 精确定位为「设备/下级平台没推流」 */
    public static PlayDiagnosis noStream(GbDevice device, String deviceId, String channelId,
                                         GbInviteSession session, int timeoutSeconds) {
        String label = peerLabel(device);
        String name = peerName(device, deviceId);
        String detail = label + " " + name + " 已在 " + timeoutSeconds
                + " 秒内未向流媒体节点推送有效视频流（INVITE 流程已发起，但 ZLM 未收到 on_stream_changed）。"
                + "常见原因是" + (isLowerPlatform(deviceId) ? "下级平台未向上级转发该通道的实时流" : "设备未推流或 RTP 流不可达")
                + "，而非平台本身故障。";
        List<String> advice = isLowerPlatform(deviceId)
                ? List.of(
                        "在下级平台侧确认该通道前端设备在线且下级平台能正常取流",
                        "确认下级平台已将该通道通过级联 INVITE 推送给本平台",
                        "核对双方传输模式（UDP / TCP）与网络连通、NAT / 防火墙是否放行 RTP",
                        "尝试切换「传输模式」与「码流档位」后重新点播")
                : List.of(
                        "确认设备正在推流、取流路数未达上限、未被其他平台独占",
                        "核对 SDP 中 stream IP 是否可达，检查 NAT / 防火墙是否放行 RTP 端口",
                        "尝试切换「传输模式」（UDP / TCP-passive / TCP-active）与「码流档位」",
                        "若刚调整过设备网络，稍后重新点播");
        return build(PlayDiagnosis.NO_STREAM, label + "未推流 / 无视频流",
                detail, advice, device, deviceId, channelId, session);
    }

    /** RTP 端口长时间无数据 */
    public static PlayDiagnosis rtpNoData(GbDevice device, String deviceId, String channelId,
                                          GbInviteSession session) {
        String label = peerLabel(device);
        return build(PlayDiagnosis.RTP_NO_DATA,
                label + "未推流（RTP 端口无数据）",
                label + " " + peerName(device, deviceId)
                        + " 已应答 INVITE，但流媒体节点 RTP 收流端口长时间未收到任何 RTP 包，判定为"
                        + (isLowerPlatform(deviceId) ? "下级平台未转发视频流" : "设备未推流") + "。",
                List.of(
                        "检查 " + label + " 到流媒体节点的网络连通（含防火墙 / NAT 对 RTP 端口的放行）",
                        "核对传输模式是否匹配（可在播放器切换 UDP / TCP-passive / TCP-active）",
                        isLowerPlatform(deviceId)
                                ? "在下级平台侧排查该通道级联推流是否成功"
                                : "确认设备取流能力正常、码流类型（主/子码流）受支持",
                        "稍后点击刷新重试"),
                device, deviceId, channelId, session);
    }

    public static PlayDiagnosis deviceBye(GbDevice device, String deviceId, String channelId,
                                          GbInviteSession session) {
        String label = peerLabel(device);
        return build(PlayDiagnosis.DEVICE_BYE,
                label + "主动结束推流（BYE）",
                label + " " + peerName(device, deviceId) + " 在流就绪前主动发送 BYE 终止了会话，"
                        + "通常由设备/下级平台拒绝本次点播、取流路数已满或网络中断触发。",
                List.of(
                        "检查 " + label + " 是否在线、取流路数是否已满或被其他平台占用",
                        isLowerPlatform(deviceId)
                                ? "在下级平台侧查看该通道级联点播日志"
                                : "查看设备端点播/取流日志",
                        "重试，或切换码流档位后再点播"),
                device, deviceId, channelId, session);
    }

    public static PlayDiagnosis interrupted(GbDevice device, String deviceId, String channelId,
                                            GbInviteSession session) {
        return build(PlayDiagnosis.INTERRUPTED,
                "点播已中断",
                "点播等待过程被中断（会话被停止或请求取消）。",
                List.of("重新点击播放发起点播"),
                device, deviceId, channelId, session);
    }

    public static PlayDiagnosis unknown(GbDevice device, String deviceId, String channelId,
                                        String reason, GbInviteSession session) {
        return build(PlayDiagnosis.UNKNOWN,
                "点播失败",
                reason == null || reason.isBlank() ? "点播未能完成，具体原因未知。" : reason,
                List.of(
                        "检查 " + peerLabel(device) + " 在线状态与网络连通性",
                        "按下方链路 ID 在服务端日志中检索详细过程",
                        "稍后重试"),
                device, deviceId, channelId, session);
    }

    private static String sipStatusMeaning(int status) {
        return switch (status) {
            case 400 -> "请求格式错误";
            case 401, 407 -> "鉴权失败";
            case 403 -> "禁止访问（可能在禁用名单）";
            case 404 -> "通道不存在或下级平台未找到该通道";
            case 408 -> "请求超时，对端未响应";
            case 480 -> "对端暂时不可用（通常离线或未就绪）";
            case 486 -> "对端忙（取流路数已满或正被点播）";
            case 487 -> "请求被对端终止";
            case 488 -> "媒体协商失败（编码或传输参数不匹配）";
            case 500, 502, 503 -> "对端服务异常";
            case 504 -> "下级平台网关超时（未及时向上级转发）";
            case -1 -> "无 SIP 响应（网络不通或对端离线）";
            default -> "对端拒绝";
        };
    }

    private static List<String> sipStatusAdvice(int status, boolean lower) {
        String peer = lower ? "下级平台" : "设备";
        return switch (status) {
            case 401, 407 -> List.of("核对 SIP 鉴权账号/密码配置", "检查设备或下级平台注册鉴权是否正常");
            case 403 -> List.of("检查该国标编码是否在下级平台黑名单中（「下级平台」页面）", "确认对端允许本平台点播");
            case 404 -> List.of(
                    lower ? "在下级平台侧确认该通道存在且已共享给本平台" : "确认设备端通道存在且已启用",
                    "重新同步目录刷新通道列表后再点播");
            case 408, 504, -1 -> List.of(
                    "检查 " + peer + " 是否在线、网络是否可达",
                    lower ? "检查与下级平台间 SIP 链路及级联转发配置" : "检查设备 SIP 端口与 NAT / 防火墙",
                    "稍后重试");
            case 480 -> List.of(
                    "确认 " + peer + " 与前端通道均在线、已就绪",
                    lower ? "在下级平台侧确认其下级设备状态" : "稍后待设备恢复后再点播");
            case 486 -> List.of(
                    "确认 " + peer + " 取流路数未达上限、未被其他平台独占",
                    "尝试切换子码流后点播",
                    "稍后重试");
            case 488 -> List.of(
                    "在播放器切换传输模式（UDP / TCP-passive / TCP-active）",
                    "切换主/子码流档位后重试",
                    lower ? "核对与下级平台的媒体能力/编码格式是否兼容" : "核对设备支持的视频编码与传输方式");
            default -> List.of(
                    "检查 " + peer + " 在线状态与点播权限/取流资源",
                    "按下方链路 ID 检索服务端日志中 INVITE 响应详情",
                    "稍后重试或切换码流档位");
        };
    }
}
