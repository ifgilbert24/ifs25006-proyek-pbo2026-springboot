package org.delcom.ifs25006springbootpayroll.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Menambahkan header keamanan HTTP, cache immutable untuk bundle ter-hash, dan no-store untuk halaman dinamis.
 */
public class SecurityHeadersFilter extends OncePerRequestFilter {

    private static final String CACHE_CONTROL_HEADER = "Cache-Control";
    private static final String IMMUTABLE_CACHE = "public, max-age=31536000, immutable";

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");
        response.setHeader("X-Frame-Options", "DENY");
        response.setHeader("Permissions-Policy", "camera=(), microphone=(), geolocation=()");

        String uri = request.getRequestURI();
        if (uri.startsWith("/VAADIN/build/")) {
            response.setHeader(CACHE_CONTROL_HEADER, IMMUTABLE_CACHE);
            filterChain.doFilter(request, new ImmutableCacheResponseWrapper(response));
            return;
        }
        if (!isStaticAsset(uri)) {
            response.setHeader(CACHE_CONTROL_HEADER, "no-store");
        }
        filterChain.doFilter(request, response);
    }

    private static boolean isStaticAsset(String uri) {
        return uri.startsWith("/VAADIN/")
                || uri.startsWith("/lumo/")
                || uri.startsWith("/icons/")
                || uri.startsWith("/uploads/")
                || uri.equals("/styles.css")
                || uri.equals("/robots.txt");
    }

    private static final class ImmutableCacheResponseWrapper extends HttpServletResponseWrapper {

        private ImmutableCacheResponseWrapper(HttpServletResponse response) {
            super(response);
        }

        @Override
        public void setHeader(String name, String value) {
            if (CACHE_CONTROL_HEADER.equalsIgnoreCase(name)) {
                return;
            }
            super.setHeader(name, value);
        }

        @Override
        public void addHeader(String name, String value) {
            if (CACHE_CONTROL_HEADER.equalsIgnoreCase(name)) {
                return;
            }
            super.addHeader(name, value);
        }
    }
}
