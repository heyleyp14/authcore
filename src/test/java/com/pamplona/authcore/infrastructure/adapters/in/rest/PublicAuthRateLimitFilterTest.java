package com.pamplona.authcore.infrastructure.adapters.in.rest;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

class PublicAuthRateLimitFilterTest {

    @Test
    void priorizaXRealIpSobreElPrimerXForwardedForFalsificado() {
        MockHttpServletRequest request = request("POST", "/api/auth/login");
        request.setRemoteAddr("10.0.0.9");
        request.addHeader("X-Real-IP", "10.0.0.1");
        request.addHeader("X-Forwarded-For", "1.2.3.4, 10.0.0.1");

        assertEquals("10.0.0.1", PublicAuthRateLimitFilter.clientKey(request));
    }

    @Test
    void usaElUltimoXForwardedForCuandoNoHayXRealIp() {
        MockHttpServletRequest request = request("POST", "/api/auth/login");
        request.setRemoteAddr("10.0.0.9");
        request.addHeader("X-Forwarded-For", "1.2.3.4, 10.0.0.7");

        assertEquals("10.0.0.7", PublicAuthRateLimitFilter.clientKey(request));
    }

    @Test
    void caeEnLaIpDeLaConexionSinCabeceras() {
        MockHttpServletRequest request = request("POST", "/api/auth/register");
        request.setRemoteAddr("10.0.0.9");

        assertEquals("10.0.0.9", PublicAuthRateLimitFilter.clientKey(request));
    }

    @Test
    void permiteLaSolicitudNormalYLaDejaPasar() throws Exception {
        PublicAuthRateLimitFilter filter = new PublicAuthRateLimitFilter(3, 60, 3, 3600);
        MockHttpServletRequest request = request("POST", "/api/auth/login");
        request.setRemoteAddr("10.0.0.1");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        assertNull(response.getHeader("Retry-After"));
    }

    @Test
    void bloqueaCon429YRetryAfterSinLlamarALaCadena() throws Exception {
        PublicAuthRateLimitFilter filter = new PublicAuthRateLimitFilter(3, 60, 1, 3600);
        MockHttpServletRequest request = request("POST", "/api/auth/register");
        request.setRemoteAddr("10.0.0.1");
        MockHttpServletResponse allowed = new MockHttpServletResponse();
        MockHttpServletResponse blocked = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, allowed, chain);
        filter.doFilter(request, blocked, chain);

        verify(chain, times(1)).doFilter(request, allowed);
        assertEquals(429, blocked.getStatus());
        assertNotNull(blocked.getHeader("Retry-After"));
        assertTrue(blocked.getContentAsString().contains("Demasiadas solicitudes"));
    }

    @Test
    void unXForwardedForFalsificadoNoEvitaElBloqueoSiXRealIpSeRepite() throws Exception {
        PublicAuthRateLimitFilter filter = new PublicAuthRateLimitFilter(1, 60, 1, 3600);
        MockHttpServletRequest first = request("POST", "/api/auth/login");
        first.setRemoteAddr("10.0.0.9");
        first.addHeader("X-Real-IP", "10.0.0.1");
        first.addHeader("X-Forwarded-For", "1.1.1.1");
        MockHttpServletRequest second = request("POST", "/api/auth/login");
        second.setRemoteAddr("10.0.0.9");
        second.addHeader("X-Real-IP", "10.0.0.1");
        second.addHeader("X-Forwarded-For", "2.2.2.2");
        MockHttpServletResponse allowed = new MockHttpServletResponse();
        MockHttpServletResponse blocked = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(first, allowed, chain);
        filter.doFilter(second, blocked, chain);

        verify(chain, times(1)).doFilter(first, allowed);
        assertEquals(429, blocked.getStatus());
    }

    private MockHttpServletRequest request(String method, String path) {
        return new MockHttpServletRequest(method, path);
    }
}
