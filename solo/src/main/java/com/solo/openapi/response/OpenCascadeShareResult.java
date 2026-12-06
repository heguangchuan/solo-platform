package com.solo.openapi.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 开放 API 共享通道操作结果。用强类型 DTO 替代 Map，字段含义固定，调用方无需猜 key。
 */
@Schema(description = "级联共享通道操作结果")
@Data
public class OpenCascadeShareResult {

    @Schema(description = "新增挂载数量")
    private int added;

    @Schema(description = "卸载数量")
    private int removed;

    @Schema(description = "清空数量")
    private int cleared;

    public static OpenCascadeShareResult added(int count) {
        OpenCascadeShareResult result = new OpenCascadeShareResult();
        result.setAdded(count);
        return result;
    }

    public static OpenCascadeShareResult removed(int count) {
        OpenCascadeShareResult result = new OpenCascadeShareResult();
        result.setRemoved(count);
        return result;
    }

    public static OpenCascadeShareResult cleared(int count) {
        OpenCascadeShareResult result = new OpenCascadeShareResult();
        result.setCleared(count);
        return result;
    }
}
