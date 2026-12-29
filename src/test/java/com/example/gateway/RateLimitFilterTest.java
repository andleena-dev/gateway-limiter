package com.example.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RateLimitFilterTest {

    private RateLimitFilter createFilter(StringRedisTemplate redisTemplate) {
        RateLimitFilter filter = new RateLimitFilter(redisTemplate);
        ReflectionTestUtils.setField(filter, "limitPerMinute", 5);
        ReflectionTestUtils.setField(filter, "windowTtlSeconds", 70L);
        ReflectionTestUtils.setField(filter, "retryAfterCapSeconds", 60L);
        return filter;
    }

    @Test
    void allowsFirstFiveRequestsAndBlocksSixthWith429() throws Exception {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> valueOps = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.increment(anyString())).thenReturn(1L, 2L, 3L, 4L, 5L, 6L);

        RateLimitFilter filter = createFilter(redisTemplate);

        for (int i = 1; i <= 5; i++) {
            MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/data");
            req.addHeader("X-User-Id", "user-1");
            MockHttpServletResponse res = new MockHttpServletResponse();

            filter.doFilter(req, res, new MockFilterChain());
            assertEquals(200, res.getStatus());
        }

        MockHttpServletRequest sixthReq = new MockHttpServletRequest("GET", "/api/data");
        sixthReq.addHeader("X-User-Id", "user-1");
        MockHttpServletResponse sixthRes = new MockHttpServletResponse();

        filter.doFilter(sixthReq, sixthRes, new MockFilterChain());
        assertEquals(429, sixthRes.getStatus());
    }

    @Test
    void fallsBackToGuestWhenHeaderMissing() throws Exception {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> valueOps = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.increment(anyString())).thenReturn(1L);

        RateLimitFilter filter = createFilter(redisTemplate);

        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/data");
        MockHttpServletResponse res = new MockHttpServletResponse();

        filter.doFilter(req, res, new MockFilterChain());
        assertEquals(200, res.getStatus());
        assertEquals("4", res.getHeader("X-RateLimit-Remaining"));
    }

    @Test
    void failsOpenWhenRedisThrowsException() throws Exception {
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> valueOps = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        when(valueOps.increment(anyString())).thenThrow(new RuntimeException("Redis down"));

        RateLimitFilter filter = createFilter(redisTemplate);

        MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/data");
        req.addHeader("X-User-Id", "user-1");
        MockHttpServletResponse res = new MockHttpServletResponse();

        filter.doFilter(req, res, new MockFilterChain());
        assertEquals(200, res.getStatus());
    }
}