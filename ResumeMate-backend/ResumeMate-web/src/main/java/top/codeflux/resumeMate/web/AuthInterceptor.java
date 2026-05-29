package top.codeflux.resumeMate.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import top.codeflux.resumeMate.service.AuthService;

import java.nio.charset.StandardCharsets;

@Component
public class AuthInterceptor implements HandlerInterceptor {

    private final AuthService authService;
    private final boolean enabled;

    public AuthInterceptor(
            AuthService authService,
            @Value("${resumemate.auth.enabled:${RESUMEMATE_AUTH_ENABLED:true}}") boolean enabled
    ) {
        this.authService = authService;
        this.enabled = enabled;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if (!enabled || "OPTIONS".equalsIgnoreCase(request.getMethod()) || isPublicEndpoint(request)) {
            return true;
        }
        if (authService.isValid(request.getHeader("Authorization"))) {
            return true;
        }
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.getWriter().write("{\"success\":false,\"data\":null,\"message\":\"未登录或登录已过期\"}");
        return false;
    }

    private boolean isPublicEndpoint(HttpServletRequest request) {
        String path = request.getRequestURI();
        return "/api/auth/login".equals(path) || path.startsWith("/api/public/");
    }
}
