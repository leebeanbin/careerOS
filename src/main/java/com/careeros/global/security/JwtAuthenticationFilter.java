package com.careeros.global.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.careeros.domain.user.entity.UserRole;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import java.io.IOException;
import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final List<String> PUBLIC_PATHS = List.of(
            "/api/v1/auth/signup", "/api/v1/auth/login", "/api/v1/auth/reissue",
            "/actuator/health"
    );

    private final JwtTokenProvider tokenProvider;
    private final RedisTokenRepository redisTokenRepository;

    @Value("${app.security.enabled:true}")
    private boolean securityEnabled;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String traceId = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        MDC.put("traceId", traceId);

        try {
            String path = request.getRequestURI();

            if (!securityEnabled) {
                // Dev/test mode: use X-User-Id header, or UserContext pre-set by test (withUser())
                String userIdHeader = request.getHeader("X-User-Id");
                Long userId = null;
                if (userIdHeader != null) {
                    userId = Long.parseLong(userIdHeader);
                } else {
                    userId = UserContext.getUserId(); // may be set by SecurityTestSupport.withUser()
                }
                if (userId != null) {
                    UserContext.setUserId(userId);
                    MDC.put("userId", String.valueOf(userId));
                }

                UserRole role = (UserRole) request.getAttribute("test-user-role");
                if (role == null) {
                    String roleHeader = request.getHeader("X-User-Role");
                    role = (roleHeader != null) ? UserRole.valueOf(roleHeader) : UserRole.USER;
                }

                // Always authenticate so Spring Security lets the request through;
                // CurrentUserArgumentResolver enforces auth at the controller level.
                setAuthentication(userId != null ? userId : -1L, role);
                chain.doFilter(request, response);
                return;
            }

            if (isPublicPath(path)) {
                chain.doFilter(request, response);
                return;
            }

            String token = extractBearerToken(request);
            if (token == null) {
                sendUnauthorized(response);
                return;
            }

            if (!tokenProvider.validateToken(token)) {
                sendUnauthorized(response);
                return;
            }

            Long userId = tokenProvider.parseUserId(token);
            UserRole role = tokenProvider.parseUserRole(token);
            if (!redisTokenRepository.isAccessTokenValid(userId, token)) {
                sendUnauthorized(response);
                return;
            }

            UserContext.setUserId(userId);
            MDC.put("userId", String.valueOf(userId));
            setAuthentication(userId, role);

            chain.doFilter(request, response);
        } finally {
            UserContext.clear();
            MDC.clear();
            SecurityContextHolder.clearContext();
        }
    }

    private boolean isPublicPath(String path) {
        // /internal/** and /actuator/** are IP-restricted by SecurityConfig
        // (hasIpAddress('127.0.0.1') ...) — this filter must defer to that
        // rule instead of enforcing JWT first, or the IP allowlist is dead
        // code and localhost-only ops endpoints become unreachable without
        // a token. Confirmed live: AdminCollectorController's manual job
        // collection trigger returned 401 even from localhost.
        return PUBLIC_PATHS.stream().anyMatch(path::startsWith)
                || path.startsWith("/actuator/")
                || path.startsWith("/internal/");
    }

    private String extractBearerToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            return header.substring(7);
        }
        return null;
    }

    private void setAuthentication(Long userId, UserRole role) {
        SimpleGrantedAuthority authority = new SimpleGrantedAuthority("ROLE_" + role.name());
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(userId, null, List.of(authority));
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    private void sendUnauthorized(HttpServletResponse response) throws IOException {
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("""
                {"status":"ERROR","code":"E002","message":"인증이 필요합니다.","data":null,"traceId":"%s"}
                """.formatted(MDC.get("traceId")));
    }
}
