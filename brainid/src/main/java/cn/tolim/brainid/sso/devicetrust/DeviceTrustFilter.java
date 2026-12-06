package cn.tolim.brainid.sso.devicetrust;

import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.data.risk.RiskProblemWriter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 30)
public class DeviceTrustFilter extends OncePerRequestFilter {

    static final String SIGNIN_PATH = ApiVersion.PREFIX + "/sign/login/signin";

    private final DeviceTrustService deviceTrustService;
    private final DeviceTrustProperties properties;

    public DeviceTrustFilter(DeviceTrustService deviceTrustService,
                             DeviceTrustProperties properties) {
        this.deviceTrustService = deviceTrustService;
        this.properties = properties;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        // Enforcement is opt-in and covers password sign-in only, leaving protocol and UC calls untouched.
        if (!properties.enforce() || !isEnforcedSignIn(request)) {
            filterChain.doFilter(request, response);
            return;
        }
        String deviceId = deviceCookie(request);
        if (deviceId == null) {
            RiskProblemWriter.write(response, HttpStatus.FORBIDDEN, "DEVICE_TRUST_REQUIRED",
                    "Sign-in requires a registered device cookie", null);
            return;
        }
        if (!deviceTrustService.isTrustedDevice(deviceId)) {
            RiskProblemWriter.write(response, HttpStatus.FORBIDDEN, "DEVICE_TRUST_UNTRUSTED",
                    "The device is not trusted or has been revoked", null);
            return;
        }
        filterChain.doFilter(request, response);
    }

    private static boolean isEnforcedSignIn(HttpServletRequest request) {
        if (!HttpMethod.POST.matches(request.getMethod())) {
            return false;
        }
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return SIGNIN_PATH.equals(path);
    }

    private String deviceCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (properties.cookieName().equals(cookie.getName()) && !cookie.getValue().isBlank()) {
                return cookie.getValue();
            }
        }
        return null;
    }
}