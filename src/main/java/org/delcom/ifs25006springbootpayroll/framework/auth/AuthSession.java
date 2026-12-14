package org.delcom.ifs25006springbootpayroll.framework.auth;

import com.vaadin.flow.server.VaadinRequest;
import com.vaadin.flow.server.VaadinResponse;
import com.vaadin.flow.server.VaadinService;
import com.vaadin.flow.server.VaadinServletResponse;
import com.vaadin.flow.server.VaadinSession;
import com.vaadin.flow.server.WrappedSession;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletResponse;
import org.delcom.ifs25006springbootpayroll.adapter.security.TokenSigner;
import org.delcom.ifs25006springbootpayroll.config.AppConfig;
import org.delcom.ifs25006springbootpayroll.domain.entity.User;
import org.delcom.ifs25006springbootpayroll.domain.repository.IUserRepository;

import java.time.Instant;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * Pengelola sesi pengguna aktif berbasis VaadinSession dan cookie bertanda tangan HMAC-SHA256.
 */
public final class AuthSession {

    public static final String COOKIE_NAME = "payroll_auth";
    private static final String USER_ID_KEY = AuthSession.class.getName() + ".userId";
    private static final String LOGGED_OUT_KEY = AuthSession.class.getName() + ".loggedOut";
    private static final long COOKIE_TTL_SECONDS = 7L * 24 * 60 * 60;

    private AuthSession() {
    }

    public static void login(User user, TokenSigner tokenSigner, AppConfig.AppSettings settings) {
        VaadinSession session = VaadinSession.getCurrent();
        if (session == null) {
            return;
        }
        session.setAttribute(LOGGED_OUT_KEY, null);
        session.setAttribute(USER_ID_KEY, user.getId());
        String token = tokenSigner.sign(user.getId(), Instant.now().plusSeconds(COOKIE_TTL_SECONDS));
        writeAuthCookie(token, (int) COOKIE_TTL_SECONDS, settings.cookieSecure());
    }

    public static void logout(AppConfig.AppSettings settings) {
        VaadinSession session = VaadinSession.getCurrent();
        if (session != null) {
            session.setAttribute(USER_ID_KEY, null);
            session.setAttribute(LOGGED_OUT_KEY, Boolean.TRUE);
            WrappedSession wrapped = session.getSession();
            if (wrapped != null) {
                wrapped.invalidate();
            }
        }
        writeAuthCookie("", 0, settings.cookieSecure());
    }

    public static Optional<User> currentUser(IUserRepository userRepository, TokenSigner tokenSigner) {
        VaadinSession session = VaadinSession.getCurrent();
        if (session == null || Boolean.TRUE.equals(session.getAttribute(LOGGED_OUT_KEY))) {
            return Optional.empty();
        }
        Object rawId = session.getAttribute(USER_ID_KEY);
        if (rawId instanceof Integer userId) {
            return userRepository.findById(userId).filter(User::isActive);
        }
        Optional<String> cookieVal = readCookieValue();
        if (cookieVal.isEmpty()) {
            return Optional.empty();
        }
        OptionalInt verified = tokenSigner.verify(cookieVal.get(), Instant.now());
        if (verified.isEmpty()) {
            return Optional.empty();
        }
        Optional<User> found = userRepository.findById(verified.getAsInt()).filter(User::isActive);
        found.ifPresent(u -> session.setAttribute(USER_ID_KEY, u.getId()));
        return found;
    }

    private static Optional<String> readCookieValue() {
        VaadinRequest req = VaadinService.getCurrentRequest();
        if (req == null || req.getCookies() == null) {
            return Optional.empty();
        }
        for (Cookie cookie : req.getCookies()) {
            if (COOKIE_NAME.equals(cookie.getName()) && cookie.getValue() != null && !cookie.getValue().isBlank()) {
                return Optional.of(cookie.getValue());
            }
        }
        return Optional.empty();
    }

    private static void writeAuthCookie(String value, int maxAgeSeconds, boolean secure) {
        VaadinResponse resp = VaadinService.getCurrentResponse();
        if (resp == null) {
            return;
        }
        StringBuilder header = new StringBuilder();
        header.append(COOKIE_NAME).append('=').append(value)
                .append("; Path=/; Max-Age=").append(maxAgeSeconds)
                .append("; HttpOnly; SameSite=Lax");
        if (secure) {
            header.append("; Secure");
        }
        if (resp instanceof VaadinServletResponse servletResp) {
            HttpServletResponse httpResp = servletResp.getHttpServletResponse();
            httpResp.addHeader("Set-Cookie", header.toString());
        } else {
            resp.setHeader("Set-Cookie", header.toString());
        }
    }
}
