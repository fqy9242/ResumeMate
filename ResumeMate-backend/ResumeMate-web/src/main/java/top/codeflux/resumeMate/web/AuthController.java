package top.codeflux.resumeMate.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import top.codeflux.resumeMate.common.ApiResponse;
import top.codeflux.resumeMate.service.AuthService;
import top.codeflux.resumeMate.service.AuthService.AuthSession;
import top.codeflux.resumeMate.service.CaptchaService;
import top.codeflux.resumeMate.service.CaptchaService.CaptchaResult;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final CaptchaService captchaService;

    public AuthController(AuthService authService, CaptchaService captchaService) {
        this.authService = authService;
        this.captchaService = captchaService;
    }

    @GetMapping("/captcha")
    public ApiResponse<CaptchaResult> captcha() {
        return ApiResponse.ok(captchaService.generate());
    }

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthSession>> login(@RequestBody LoginRequest request) {
        if (!captchaService.validate(request.captchaId(), request.captchaCode())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiResponse.fail("验证码错误或已失效"));
        }
        try {
            return ResponseEntity.ok(ApiResponse.ok(authService.login(request.username(), request.password())));
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiResponse.fail(exception.getMessage()));
        }
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<AuthSession>> register(@RequestBody RegisterRequest request) {
        if (!captchaService.validate(request.captchaId(), request.captchaCode())) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(ApiResponse.fail("验证码错误或已失效"));
        }
        try {
            return ResponseEntity.ok(ApiResponse.ok(authService.register(request.username(), request.password())));
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(ApiResponse.fail(exception.getMessage()));
        }
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(@RequestHeader(value = "Authorization", required = false) String authorization) {
        authService.logout(authorization);
        return ApiResponse.ok(null);
    }

    public record LoginRequest(String username, String password, String captchaId, String captchaCode) {
    }

    public record RegisterRequest(String username, String password, String captchaId, String captchaCode) {
    }
}
