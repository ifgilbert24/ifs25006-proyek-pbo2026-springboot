package org.delcom.ifs25006springbootpayroll.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Menambahkan header keamanan HTTP dan Cache-Control no-store untuk halaman non-statis.
 */
public class SecurityHeadersFilter extends OncePerRequestFilter {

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
        if (!isStaticAsset(uri)) {
            response.setHeader("Cache-Control", "no-store");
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
}
