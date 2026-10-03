package top.codeflux.resumeMate.web;

import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import top.codeflux.resumeMate.common.ApiResponse;

@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @Value("${spring.servlet.multipart.max-file-size:20MB}")
    private String maxFileSize;

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiResponse<Void>> handleMaxUploadSizeExceeded(MaxUploadSizeExceededException exception) {
        log.warn("Upload rejected because the file exceeds the configured size limit");
        return response(HttpStatus.PAYLOAD_TOO_LARGE, "上传文件超过系统大小限制，单个文件最大支持 " + maxFileSize + "，请压缩文件后重试。");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiResponse<Void>> handleBadRequest(IllegalArgumentException exception) {
        return response(HttpStatus.BAD_REQUEST, messageOf(exception, "请求参数不正确，请检查后重试。"));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Void>> handleValidation(MethodArgumentNotValidException exception) {
        String message = exception.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(error -> error.getField() + "：" + error.getDefaultMessage())
                .orElse("请求参数不正确，请检查后重试。");
        return response(HttpStatus.BAD_REQUEST, message);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiResponse<Void>> handleConstraintViolation(ConstraintViolationException exception) {
        return response(HttpStatus.BAD_REQUEST, messageOf(exception, "请求参数不正确，请检查后重试。"));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiResponse<Void>> handleUnreadableRequest(HttpMessageNotReadableException exception) {
        String detail = exception.getMostSpecificCause() == null ? "" : exception.getMostSpecificCause().getMessage();
        if (detail != null && !detail.isBlank()) {
            log.warn("Request body could not be deserialized: {}", detail);
        }
        return response(HttpStatus.BAD_REQUEST, "请求数据格式不正确，请检查 JSON 内容后重试。");
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ApiResponse<Void>> handleIllegalState(IllegalStateException exception) {
        String message = messageOf(exception, "");
        if (message.contains("No authenticated user")) {
            return response(HttpStatus.UNAUTHORIZED, "登录状态已失效，请重新登录。");
        }
        if (message.startsWith("积分不足：")) {
            return response(HttpStatus.PAYMENT_REQUIRED, message);
        }
        if (message.startsWith("AI简历优化失败：")) {
            log.warn("AI resume generation was rejected: {}", message);
            return response(HttpStatus.INTERNAL_SERVER_ERROR, message);
        }
        log.warn("Request rejected because of illegal state", exception);
        return response(HttpStatus.INTERNAL_SERVER_ERROR, "服务暂时无法处理请求，请稍后重试。");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleUnexpectedException(Exception exception) {
        log.error("Unexpected API error", exception);
        return response(HttpStatus.INTERNAL_SERVER_ERROR, "服务暂时无法处理请求，请稍后重试。");
    }

    private ResponseEntity<ApiResponse<Void>> response(HttpStatus status, String message) {
        return ResponseEntity.status(status).body(ApiResponse.fail(message));
    }

    private String messageOf(Exception exception, String fallback) {
        String message = exception == null ? "" : exception.getMessage();
        return message == null || message.isBlank() ? fallback : message;
    }
}
