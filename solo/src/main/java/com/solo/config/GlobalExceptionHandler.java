package com.solo.config;

import com.solo.common.PlayDiagnosisException;
import com.solo.common.Result;
import com.solo.common.ServiceException;
import com.solo.system.constant.SystemConstants;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.MDC;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.nio.charset.StandardCharsets;

@Slf4j
@RestControllerAdvice
@RequiredArgsConstructor
public class GlobalExceptionHandler {

    private final ConsoleFrontend consoleFrontend;

    @ExceptionHandler(PlayDiagnosisException.class)
    public ResponseEntity<Result<com.solo.gb28181.response.PlayDiagnosis>> handlePlayDiagnosis(PlayDiagnosisException e) {
        log.warn("[全局异常] 点播诊断 requestId={} 编码:{} 错误:{} 分类:{}", MDC.get("requestId"),
                e.getCode(), e.getMessage(), e.getDiagnosis() == null ? "-" : e.getDiagnosis().getCategory());
        Result<com.solo.gb28181.response.PlayDiagnosis> body =
                Result.error(e.getCode(), e.getMessage(), e.getDiagnosis());
        return switch (e.getCode()) {
            case SystemConstants.HTTP_BAD_REQUEST,
                 SystemConstants.HTTP_UNAUTHORIZED,
                 SystemConstants.HTTP_FORBIDDEN,
                 SystemConstants.HTTP_NOT_FOUND,
                 SystemConstants.HTTP_TOO_MANY_REQUESTS,
                 SystemConstants.HTTP_INTERNAL_ERROR -> ResponseEntity.status(e.getCode()).body(body);
            default -> ResponseEntity.ok(body);
        };
    }

    @ExceptionHandler(ServiceException.class)
    public ResponseEntity<Result<Void>> handleServiceException(ServiceException e) {
        log.warn("[全局异常] 业务异常 编码:{} 错误:{}", e.getCode(), e.getMessage());
        Result<Void> body = Result.error(e.getCode(), e.getMessage());
        return switch (e.getCode()) {
            case SystemConstants.HTTP_BAD_REQUEST,
                 SystemConstants.HTTP_UNAUTHORIZED,
                 SystemConstants.HTTP_FORBIDDEN,
                 SystemConstants.HTTP_NOT_FOUND,
                 SystemConstants.HTTP_TOO_MANY_REQUESTS,
                 SystemConstants.HTTP_INTERNAL_ERROR -> ResponseEntity.status(e.getCode()).body(body);
            default -> ResponseEntity.ok(body);
        };
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Result<Void>> handleMaxUploadSizeExceeded(MaxUploadSizeExceededException e) {
        log.warn("上传文件超过限制: {}", e.getMessage());
        return ResponseEntity.status(SystemConstants.HTTP_BAD_REQUEST)
                .body(Result.error(SystemConstants.HTTP_BAD_REQUEST, "上传文件不能超过 20MB"));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public Result<Void> handleIllegalArgument(IllegalArgumentException e) {
        log.error("参数错误: {}", e.getMessage());
        return Result.error(SystemConstants.HTTP_BAD_REQUEST, e.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<Void> handleValidation(MethodArgumentNotValidException e) {
        String msg = e.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(err -> err.getField() + " " + err.getDefaultMessage())
                .orElse("参数校验失败");
        log.warn("参数校验失败: {}", msg);
        return Result.error(SystemConstants.HTTP_BAD_REQUEST, msg);
    }

    /**
     * 静态资源 404：SPA 路由（无扩展名、非 API）回落控制台 index.html，
     * 保证 history 路由刷新与根路径访问总能出页面；API 与静态资源 404 保持原语义。
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<?> handleNoResourceFound(NoResourceFoundException e, HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        boolean spaRoute = !path.contains(".") && !path.startsWith("/api/") && !path.startsWith("/open-api/");
        byte[] index = spaRoute ? consoleFrontend.indexHtml() : null;
        if (index != null) {
            return ResponseEntity.ok()
                    .contentType(new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8))
                    .body(index);
        }
        log.debug("[静态资源不存在] {}", path);
        return ResponseEntity.status(SystemConstants.HTTP_NOT_FOUND)
                .body(Result.error(SystemConstants.HTTP_NOT_FOUND, "资源不存在"));
    }

    @ExceptionHandler(Exception.class)
    public Result<Void> handleException(Exception e) {
        log.error("系统异常", e);
        return Result.error("系统异常，请联系管理员");
    }
}
