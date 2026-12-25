package com.solo.gb28181.support;

import com.solo.gb28181.entity.GbDevice;
import com.solo.gb28181.entity.GbDeviceChannel;
import com.solo.gb28181.entity.GbInviteSession;
import com.solo.gb28181.response.PlayDiagnosis;
import com.solo.gb28181.utils.SipUtils;
import org.slf4j.MDC;


/**
 * 点播失败诊断构造器。
 * <p>把点播链路各阶段的失败（前置校验、SIP INVITE 拒绝、等待流就绪超时、RTP 无数据、设备 BYE 等）
 * 转成「精确原因 + 排查建议 + 链路 ID」的结构化结论。设备与下级平台在库里不再区分（source 统一 REGISTER），
 * 因此用国标编码类型码（200-214 为中心/平台类）判定下级平台，文案上明确点出「下级平台」。</p>
 */
public final class PlayDiagnosisFactory {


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
        t.setRequestId(MDC.get("requestId"));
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
            String category, String title, String detail, String advice,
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
                "找不到设备",
                "设备可能已删除或尚未接入。",
                "请刷新设备列表后重试。",
                null, deviceId, channelId, null);
    }

    public static PlayDiagnosis deviceOffline(GbDevice device, String deviceId, String channelId) {
        return build(PlayDiagnosis.DEVICE_OFFLINE,
                peerLabel(device) + "离线",
                "当前无法连接到" + peerLabel(device) + "。",
                "请确认" + peerLabel(device) + "已恢复在线后重试。",
                device, deviceId, channelId, null);
    }

    public static PlayDiagnosis channelNotFound(GbDevice device, String deviceId, String channelId) {
        return build(PlayDiagnosis.CHANNEL_NOT_FOUND,
                "找不到通道",
                "当前目录中没有该通道。",
                "请同步目录后重新选择通道。",
                device, deviceId, channelId, null);
    }

    public static PlayDiagnosis channelOffline(GbDevice device, GbDeviceChannel channel,
                                               String deviceId, String channelId) {
        return build(PlayDiagnosis.CHANNEL_OFFLINE,
                "通道暂不可用",
                "当前无法确认通道在线。",
                "请确认摄像头已联网后重试。",
                device, deviceId, channelId, null);
    }

    public static PlayDiagnosis inviting(GbDevice device, String deviceId, String channelId, GbInviteSession session) {
        return build(PlayDiagnosis.INVITING,
                "正在连接该通道",
                "上一次播放请求尚未完成。",
                "请等待几秒后重试。",
                device, deviceId, channelId, session);
    }

    public static PlayDiagnosis rtpPortFail(GbDevice device, String deviceId, String channelId, String reason) {
        return build(PlayDiagnosis.MEDIA_SERVER,
                "视频服务暂不可用",
                "暂时无法为本次播放分配资源。",
                "请稍后重试。",
                device, deviceId, channelId, null);
    }

    public static PlayDiagnosis sipProviderFail(GbDevice device, String deviceId, String channelId) {
        return build(PlayDiagnosis.SIP_PROVIDER,
                "播放服务尚未就绪",
                "平台暂时无法发送播放请求。",
                "请稍后重试。",
                device, deviceId, channelId, null);
    }

    public static PlayDiagnosis noResponse(GbDevice device, String deviceId, String channelId,
                                           GbInviteSession session) {
        String peer = isLowerPlatform(deviceId) ? "下级平台" : "设备";
        return build(PlayDiagnosis.NO_RESPONSE, peer + "未响应",
                "未收到" + peer + "的播放应答，可能已离线或连接中断。",
                "请确认" + peer + "已启动并在线后重试。",
                device, deviceId, channelId, session);
    }

    public static PlayDiagnosis inviteRejected(GbDevice device, String deviceId, String channelId,
                                               int status, GbInviteSession session) {
        String peer = isLowerPlatform(deviceId) ? "下级平台" : "设备";
        if (status < 300 || status > 699) {
            return noResponse(device, deviceId, channelId, session);
        }
        ResponseHint hint = responseHint(status);
        PlayDiagnosis result = build(PlayDiagnosis.INVITE_REJECTED,
                peer + "：" + hint.title() + "（" + status + "）", hint.detail(),
                responseAdvice(status, peer), device, deviceId, channelId, session);
        result.getTrace().setSipStatus(status);
        return result;
    }

    private record ResponseHint(String title, String detail) {}

    private static ResponseHint responseHint(int status) {
        return switch (status) {
            case 300 -> new ResponseHint("提供了多个播放地址", "需要重新选择播放地址。");
            case 301 -> new ResponseHint("播放地址已变更", "原来的播放地址已失效。");
            case 302 -> new ResponseHint("临时更换了播放地址", "当前视频需要通过其他地址播放。");
            case 305 -> new ResponseHint("要求通过指定服务访问", "当前连接方式无法直接播放。");
            case 380 -> new ResponseHint("建议改用其他服务", "当前播放方式暂不可用。");
            case 400 -> new ResponseHint("无法识别播放请求", "收到的播放信息格式不正确或缺少必要内容。");
            case 401 -> new ResponseHint("要求验证身份", "本次播放尚未通过身份验证。");
            case 402 -> new ResponseHint("要求付费", "当前服务需要付费后才能使用。");
            case 403 -> new ResponseHint("拒绝了播放请求", "当前访问受限，可能没有该通道的播放权限。");
            case 404 -> new ResponseHint("未找到播放目标", "该通道可能已删除或尚未共享。");
            case 405 -> new ResponseHint("不支持此操作", "当前地址不接受播放请求。");
            case 406 -> new ResponseHint("无法按要求返回内容", "双方支持的响应格式不一致。");
            case 407 -> new ResponseHint("要求通过中间服务验证身份", "连接所经过的服务需要额外验证。");
            case 408 -> new ResponseHint("报告请求超时", "未能在规定时间内完成播放请求。");
            case 410 -> new ResponseHint("播放目标已移除", "原通道已不再提供服务。");
            case 412 -> new ResponseHint("请求条件不匹配", "播放信息可能已经过期。");
            case 413 -> new ResponseHint("收到的请求内容过大", "播放请求超出了允许的大小。");
            case 414 -> new ResponseHint("收到的地址过长", "播放地址超出了允许的长度。");
            case 415 -> new ResponseHint("不支持请求内容的格式", "双方使用的播放信息格式不兼容。");
            case 416 -> new ResponseHint("不支持当前地址类型", "播放地址的类型无法识别。");
            case 417 -> new ResponseHint("不支持当前资源优先级", "无法按请求指定的优先级提供服务。");
            case 420 -> new ResponseHint("不支持所需的扩展功能", "双方支持的播放功能不一致。");
            case 421 -> new ResponseHint("要求额外的扩展功能", "当前播放请求缺少所需功能。");
            case 422 -> new ResponseHint("要求更长的连接时间", "请求的连接有效期太短。");
            case 423 -> new ResponseHint("要求更长的有效期", "请求的有效时间低于允许的最小值。");
            case 424 -> new ResponseHint("无法使用位置信息", "请求中的位置不符合要求。");
            case 425 -> new ResponseHint("不接受当前提示信息", "请求中的提示信息不符合要求。");
            case 428 -> new ResponseHint("要求提供身份信息", "请求中缺少必要的身份信息。");
            case 429 -> new ResponseHint("要求确认转介方身份", "未能确认是谁转介了这次播放请求。");
            case 430 -> new ResponseHint("连接已失效", "原有连接已断开。");
            case 433 -> new ResponseHint("拒绝匿名访问", "播放前需要确认访问者身份。");
            case 436 -> new ResponseHint("无法识别身份凭据来源", "无法找到有效的身份验证信息。");
            case 437 -> new ResponseHint("无法验证身份凭据", "身份凭据暂时无法使用。");
            case 438 -> new ResponseHint("身份验证未通过", "请求中的身份信息无效。");
            case 439 -> new ResponseHint("不支持当前连接方式", "中间服务不支持所需的连接方式。");
            case 440 -> new ResponseHint("转发目标过多", "同时转发的目标数量已超过限制。");
            case 469 -> new ResponseHint("不支持请求的信息类型", "双方支持的功能不一致。");
            case 470 -> new ResponseHint("要求提供访问许可", "尚未获得所需的访问许可。");
            case 480 -> new ResponseHint("暂时不可用", "设备可能离线或尚未准备好播放。");
            case 481 -> new ResponseHint("未找到本次连接", "原播放连接可能已结束。");
            case 482 -> new ResponseHint("检测到重复转发", "播放请求在多个平台之间循环转发。");
            case 483 -> new ResponseHint("转发次数过多", "播放请求经过的平台数量已超过限制。");
            case 484 -> new ResponseHint("收到的播放地址不完整", "缺少定位该通道所需的信息。");
            case 485 -> new ResponseHint("无法确定播放目标", "当前地址对应多个可能的目标。");
            case 486 -> new ResponseHint("当前正忙", "通道可能正在使用，或同时观看的人数已达上限。");
            case 487 -> new ResponseHint("已终止本次请求", "播放开始前，请求已被取消。");
            case 488 -> new ResponseHint("不接受当前播放参数", "所选视频格式或传输方式可能不受支持。");
            case 489 -> new ResponseHint("不支持该事件", "请求的事件类型无法处理。");
            case 491 -> new ResponseHint("正在处理其他请求", "上一次操作尚未结束。");
            case 493 -> new ResponseHint("无法读取加密内容", "请求中的加密信息无法解开。");
            case 494 -> new ResponseHint("要求安全连接", "当前连接未满足安全要求。");
            case 500 -> new ResponseHint("处理播放请求时出错", "服务内部出现异常。");
            case 501 -> new ResponseHint("尚未提供此功能", "当前版本不支持所请求的操作。");
            case 502 -> new ResponseHint("收到无效的转发结果", "关联服务未返回有效的播放信息。");
            case 503 -> new ResponseHint("服务暂时不可用", "服务可能正在维护或当前负载过高。");
            case 504 -> new ResponseHint("等待其他服务超时", "关联服务未能及时回应。");
            case 505 -> new ResponseHint("不支持当前协议版本", "双方使用的通信版本不兼容。");
            case 513 -> new ResponseHint("收到的消息过大", "播放信息超出了处理上限。");
            case 555 -> new ResponseHint("不支持推送功能", "服务无法通过推送唤醒目标设备。");
            case 580 -> new ResponseHint("未满足播放条件", "当前网络或资源条件无法满足播放要求。");
            case 600 -> new ResponseHint("所有可用线路都在忙", "暂时没有空闲的播放线路。");
            case 603 -> new ResponseHint("拒绝了本次播放", "播放请求已被明确拒绝。");
            case 604 -> new ResponseHint("未找到可用的播放目标", "相关服务中均未找到该通道。");
            case 606 -> new ResponseHint("不接受当前播放方式", "现有播放参数无法满足要求。");
            case 607 -> new ResponseHint("不希望接收本次请求", "对方已明确拒绝接收这类请求。");
            case 608 -> new ResponseHint("播放请求被拦截", "中间服务根据访问规则拦截了请求。");
            default -> new ResponseHint("未能开始播放", "对方未提供可识别的失败原因。");
        };
    }

    private static String responseAdvice(int status, String peer) {
        return switch (status) {
            case 401, 407, 428, 429, 433, 436, 437, 438 -> "请联系管理员核对" + peer + "的认证信息。";
            case 403, 470, 603, 607, 608 -> "请联系管理员确认该通道是否允许观看。";
            case 404, 410, 484, 485, 604 -> "请刷新通道列表后重新选择通道。";
            case 408, 430, 480, 504 -> "请确认" + peer + "在线后重试。";
            case 486, 491, 500, 502, 503, 580, 600 -> "请稍等片刻再试。";
            case 488, 606 -> "请切换清晰度或传输方式后重试。";
            case 481, 487 -> "请重新点击播放。";
            default -> "请联系管理员并提供本次返回码。";
        };
    }

    public static PlayDiagnosis inviteException(GbDevice device, String deviceId, String channelId,
                                                String reason, GbInviteSession session) {
        return build(PlayDiagnosis.INVITE_REJECTED,
                "无法发起播放",
                "平台未能向" + peerLabel(device) + "发送播放请求。",
                "请检查网络连接后重试。",
                device, deviceId, channelId, session);
    }

    public static PlayDiagnosis noStream(GbDevice device, String deviceId, String channelId,
                                         GbInviteSession session, int timeoutSeconds) {
        return build(PlayDiagnosis.NO_STREAM,
                "等待视频超时",
                "等待 " + timeoutSeconds + " 秒后仍未收到可播放的视频。",
                "请稍后重试或切换清晰度。",
                device, deviceId, channelId, session);
    }

    /** RTP 端口长时间无数据 */
    public static PlayDiagnosis rtpNoData(GbDevice device, String deviceId, String channelId,
                                          GbInviteSession session) {
        return build(PlayDiagnosis.RTP_NO_DATA,
                "未收到视频",
                "连接后一直没有收到视频数据。",
                "请确认摄像头在线后重试。",
                device, deviceId, channelId, session);
    }

    public static PlayDiagnosis deviceBye(GbDevice device, String deviceId, String channelId,
                                          GbInviteSession session) {
        return build(PlayDiagnosis.DEVICE_BYE,
                peerLabel(device) + "结束了播放",
                "视频开始前连接已被关闭。",
                "请稍后重新播放。",
                device, deviceId, channelId, session);
    }

    public static PlayDiagnosis interrupted(GbDevice device, String deviceId, String channelId,
                                            GbInviteSession session) {
        return build(PlayDiagnosis.INTERRUPTED,
                "播放已中断",
                "本次播放请求已取消。",
                "请重新点击播放。",
                device, deviceId, channelId, session);
    }

    public static PlayDiagnosis unknown(GbDevice device, String deviceId, String channelId,
                                        String reason, GbInviteSession session) {
        return build(PlayDiagnosis.UNKNOWN,
                "播放失败",
                "暂时无法播放该通道的视频。",
                "请重试，若仍失败请向管理员提供链路 ID。",
                device, deviceId, channelId, session);
    }

}
