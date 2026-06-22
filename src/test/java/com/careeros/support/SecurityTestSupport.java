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
}
