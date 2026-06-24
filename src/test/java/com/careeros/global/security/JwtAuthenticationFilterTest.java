package com.careeros.global.security;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterTest {

    @Mock
    private JwtTokenProvider tokenProvider;

    @Mock
    private RedisTokenRepository redisTokenRepository;

    private JwtAuthenticationFilter filter;

    @BeforeEach
    void setUp() {
        filter = new JwtAuthenticationFilter(tokenProvider, redisTokenRepository);
        ReflectionTestUtils.setField(filter, "securityEnabled", true);
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    @Test
    void validToken_authenticatesAndSetsUserContext() throws Exception {
        String token = "valid.jwt.token";
        Long userId = 1L;
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/jobs");
        request.addHeader("Authorization", "Bearer " + token);
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        when(tokenProvider.validateToken(token)).thenReturn(true);
        when(tokenProvider.parseUserId(token)).thenReturn(userId);
        when(tokenProvider.parseUserRole(token)).thenReturn(com.careeros.domain.user.entity.UserRole.USER);
        when(redisTokenRepository.isAccessTokenValid(userId, token)).thenReturn(true);

        filter.doFilterInternal(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(chain.getRequest()).isNotNull();
    }

    @Test
    void invalidToken_returns401() throws Exception {
        String token = "bad.token";
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/jobs");
        request.addHeader("Authorization", "Bearer " + token);
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        when(tokenProvider.validateToken(token)).thenReturn(false);

        filter.doFilterInternal(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(chain.getRequest()).isNull();
    }

    @Test
    void tokenNotInRedis_returns401() throws Exception {
        String token = "valid.jwt.token";
        Long userId = 2L;
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/jobs");
        request.addHeader("Authorization", "Bearer " + token);
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        when(tokenProvider.validateToken(token)).thenReturn(true);
        when(tokenProvider.parseUserId(token)).thenReturn(userId);
        when(tokenProvider.parseUserRole(token)).thenReturn(com.careeros.domain.user.entity.UserRole.USER);
        when(redisTokenRepository.isAccessTokenValid(userId, token)).thenReturn(false);

        filter.doFilterInternal(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(401);
    }

    @Test
    void publicPath_noTokenRequired() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilterInternal(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(chain.getRequest()).isNotNull();
        verifyNoInteractions(tokenProvider);
    }

    @Test
    void devMode_xUserIdHeader_setsUserContext() throws Exception {
        ReflectionTestUtils.setField(filter, "securityEnabled", false);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/jobs");
        request.addHeader("X-User-Id", "42");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilterInternal(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(chain.getRequest()).isNotNull();
        verifyNoInteractions(tokenProvider);
    }
}
