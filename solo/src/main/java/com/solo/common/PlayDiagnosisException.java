package com.solo.common;

import com.solo.gb28181.response.PlayDiagnosis;
import lombok.Getter;

/**
 * 携带结构化诊断信息的业务异常，用于点播失败等需要向前端返回精确原因、排查建议与链路 ID 的场景。
 * <p>继承 {@link ServiceException} 以复用全局异常处理与开放 API 错误码映射：message 保留原技术文案
 * （如「点播超时」「设备离线，无法点播」），结构化诊断独立挂在 {@link #diagnosis} 上，互不影响。</p>
 */
@Getter
public class PlayDiagnosisException extends ServiceException {

    private final PlayDiagnosis diagnosis;

    public PlayDiagnosisException(String message, PlayDiagnosis diagnosis) {
        super(message);
        this.diagnosis = diagnosis;
    }

    public PlayDiagnosisException(int code, String message, PlayDiagnosis diagnosis) {
        super(code, message);
        this.diagnosis = diagnosis;
    }
}
