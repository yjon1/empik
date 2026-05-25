package ab.empik.coupon.controller;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ClientIpResolverTest {

    private final ClientIpResolver resolver = new ClientIpResolver();

    @Test
    void shouldReturnFirstIpFromXForwardedForHeader() {
        HttpServletRequest request = mockRequestWithHeader("X-Forwarded-For", "1.2.3.4, 5.6.7.8");
        assertEquals("1.2.3.4", resolver.resolve(request));
    }

    @Test
    void shouldTrimWhitespaceFromExtractedIp() {
        HttpServletRequest request = mockRequestWithHeader("X-Forwarded-For", "  1.2.3.4  , 5.6.7.8");
        assertEquals("1.2.3.4", resolver.resolve(request));
    }

    @Test
    void shouldFallbackToXRealIpWhenXForwardedForIsAbsent() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getHeader("X-Forwarded-For")).thenReturn(null);
        when(request.getHeader("X-Real-IP")).thenReturn("2.2.2.2");
        assertEquals("2.2.2.2", resolver.resolve(request));
    }

    @Test
    void shouldSkipHeadersWithValueUnknown() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getHeader("X-Forwarded-For")).thenReturn("unknown");
        when(request.getHeader("X-Real-IP")).thenReturn("3.3.3.3");
        assertEquals("3.3.3.3", resolver.resolve(request));
    }

    @Test
    void shouldSkipEmptyHeaderValues() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getHeader("X-Forwarded-For")).thenReturn("");
        when(request.getHeader("X-Real-IP")).thenReturn("4.4.4.4");
        assertEquals("4.4.4.4", resolver.resolve(request));
    }

    @Test
    void shouldFallbackToRemoteAddrWhenAllHeadersAbsent() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        for (String h : new String[]{"X-Forwarded-For","X-Real-IP","Proxy-Client-IP","WL-Proxy-Client-IP","HTTP_CLIENT_IP","HTTP_X_FORWARDED_FOR"}) {
            when(request.getHeader(h)).thenReturn(null);
        }
        when(request.getRemoteAddr()).thenReturn("9.9.9.9");
        assertEquals("9.9.9.9", resolver.resolve(request));
    }

    // --- helpers ---

    private HttpServletRequest mockRequestWithHeader(String header, String value) {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getHeader(header)).thenReturn(value);
        return request;
    }
}

