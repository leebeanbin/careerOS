package com.careeros.support;

import com.careeros.global.security.UserContext;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

public class SecurityTestSupport {

    public static RequestPostProcessor withUser(Long userId) {
        return request -> {
            UserContext.setUserId(userId);
            return request;
        };
    }

    public static RequestPostProcessor withUser(Long userId, com.careeros.domain.user.entity.UserRole role) {
        return request -> {
            UserContext.setUserId(userId);
            request.setAttribute("test-user-role", role);
            return request;
        };
    }
}
