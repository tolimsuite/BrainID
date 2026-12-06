package cn.tolim.brainid.communal.data.risk;

public final class RateLimitPathClassifier {

    private RateLimitPathClassifier() {
    }

    public static RateLimitScope classify(String path) {
        if (path == null || path.isEmpty()) {
            return null;
        }
        if (path.startsWith("/sign/login/otp/")
                || path.startsWith("/sign/login/password/")
                || path.startsWith("/uc/verification/")
                || path.startsWith("/sign/passwordless/email-otp/")
                || path.equals("/sign/passwordless/magic-link")) {
            return RateLimitScope.OTP;
        }
        if (isTokenPath(path)) {
            return RateLimitScope.TOKEN;
        }
        if (path.equals("/sign/login") || path.startsWith("/sign/login/")
                || path.equals("/login") || path.startsWith("/login/")
                || path.startsWith("/sign/passwordless/")
                || path.startsWith("/sign/face/")
                || path.startsWith("/sign/federation/")
                || path.startsWith("/sign/device/")
                || path.equals("/sign/wsfed") || path.equals("/sign/wsfed/")
                || path.equals("/session") || path.startsWith("/session/")
                || path.equals("/impersonation/consume")) {
            return RateLimitScope.LOGIN;
        }
        if (path.equals("/uc") || path.startsWith("/uc/")) {
            return RateLimitScope.UC;
        }
        if (path.equals("/open/idm") || path.startsWith("/open/idm/")) {
            return RateLimitScope.OPENAPI;
        }
        return null;
    }

    private static boolean isTokenPath(String path) {
        return path.equals("/authz/oauth/v20/token")
                || path.equals("/authz/oauth/v20/device_authorization")
                || path.equals("/authz/oauth/v20/par")
                || path.equals("/authz/oauth/v20/backchannel_authentication")
                || path.equals("/authz/oauth/v20/register");
    }
}