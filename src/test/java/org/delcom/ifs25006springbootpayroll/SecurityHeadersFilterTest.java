package org.delcom.ifs25006springbootpayroll;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletResponse;
import org.delcom.ifs25006springbootpayroll.config.SecurityHeadersFilter;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class SecurityHeadersFilterTest {

    @Test
    void setsSecurityHeadersAndNoStoreOnlyOnDynamicRoutes() throws Exception {
        SecurityHeadersFilter filter = new SecurityHeadersFilter();
        for (String path : new String[]{"/payroll", "/login", "/"}) {
            MockHttpServletRequest req = new MockHttpServletRequest("GET", path);
            MockHttpServletResponse res = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);
            filter.doFilter(req, res, chain);
            assertEquals("nosniff", res.getHeader("X-Content-Type-Options"));
            assertEquals("strict-origin-when-cross-origin", res.getHeader("Referrer-Policy"));
            assertEquals("DENY", res.getHeader("X-Frame-Options"));
            assertEquals("camera=(), microphone=(), geolocation=()", res.getHeader("Permissions-Policy"));
            assertEquals("no-store", res.getHeader("Cache-Control"));
            verify(chain).doFilter(req, res);
        }

        MockHttpServletRequest buildReq = new MockHttpServletRequest("GET", "/VAADIN/build/app.js");
        MockHttpServletResponse buildRes = new MockHttpServletResponse();
        filter.doFilter(buildReq, buildRes, (request, response) -> {
            HttpServletResponse wrapped = (HttpServletResponse) response;
            wrapped.setHeader("Cache-Control", "max-age=3600");
            wrapped.addHeader("Cache-Control", "no-cache");
            wrapped.setHeader("X-Test", "1");
            wrapped.addHeader("X-Add", "2");
        });
        assertEquals("nosniff", buildRes.getHeader("X-Content-Type-Options"));
        assertEquals("public, max-age=31536000, immutable", buildRes.getHeader("Cache-Control"));
        assertEquals("1", buildRes.getHeader("X-Test"));
        assertEquals("2", buildRes.getHeader("X-Add"));

        for (String staticPath : new String[]{"/VAADIN/static/client.js", "/lumo/lumo.css", "/icons/icon.png", "/uploads/a.png", "/styles.css", "/robots.txt"}) {
            MockHttpServletRequest req = new MockHttpServletRequest("GET", staticPath);
            MockHttpServletResponse res = new MockHttpServletResponse();
            FilterChain chain = mock(FilterChain.class);
            filter.doFilter(req, res, chain);
            assertEquals("nosniff", res.getHeader("X-Content-Type-Options"));
            assertNull(res.getHeader("Cache-Control"));
        }
    }
}
