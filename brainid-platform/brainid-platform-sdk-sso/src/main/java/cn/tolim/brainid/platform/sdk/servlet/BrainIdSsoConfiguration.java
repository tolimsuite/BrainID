package cn.tolim.brainid.platform.sdk.servlet;

import cn.tolim.brainid.platform.sdk.client.BrainIdOidcOperations;
import cn.tolim.brainid.platform.sdk.client.BrainIdPdpOperations;

import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.util.List;

public final class BrainIdSsoConfiguration {

    public static final String DEFAULT_LOGIN_PATH = "/brainid/login";
    public static final String DEFAULT_CALLBACK_PATH = "/brainid/callback";
    public static final String DEFAULT_LOGOUT_PATH = "/brainid/logout";

    private final BrainIdOidcOperations oidc;
    private final BrainIdPdpOperations pdp;
    private final URI redirectUri;
    private final URI postLogoutRedirectUri;
    private final String loginPath;
    private final String callbackPath;
    private final String logoutPath;
    private final List<String> excludedPaths;
    private final List<String> scopes;
    private final String defaultReturnPath;
    private final String returnUrlParameter;
    private final Duration refreshSkew;
    private final BrainIdPermissionResolver permissionResolver;
    private final BrainIdDataRequestResolver dataRequestResolver;
    private final Clock clock;
    private final boolean revokeOnLogout;
    private final boolean redirectOnUnauthenticated;
    private final boolean denyUnmappedPermissions;

    private BrainIdSsoConfiguration(Builder builder) {
        this.oidc = builder.oidc;
        this.pdp = builder.pdp;
        this.redirectUri = builder.redirectUri;
        this.postLogoutRedirectUri = builder.postLogoutRedirectUri;
        this.loginPath = builder.loginPath;
        this.callbackPath = builder.callbackPath;
        this.logoutPath = builder.logoutPath;
        this.excludedPaths = List.copyOf(builder.excludedPaths);
        this.scopes = List.copyOf(builder.scopes);
        this.defaultReturnPath = builder.defaultReturnPath;
        this.returnUrlParameter = builder.returnUrlParameter;
        this.refreshSkew = builder.refreshSkew;
        this.permissionResolver = builder.permissionResolver;
        this.dataRequestResolver = builder.dataRequestResolver;
        this.clock = builder.clock;
        this.revokeOnLogout = builder.revokeOnLogout;
        this.redirectOnUnauthenticated = builder.redirectOnUnauthenticated;
        this.denyUnmappedPermissions = builder.denyUnmappedPermissions;
    }

    public static Builder builder(
            BrainIdOidcOperations oidc, BrainIdPdpOperations pdp) {
        return new Builder(oidc, pdp);
    }

    public BrainIdOidcOperations oidc() {
        return oidc;
    }

    public BrainIdPdpOperations pdp() {
        return pdp;
    }

    public URI redirectUri() {
        return redirectUri;
    }

    public URI postLogoutRedirectUri() {
        return postLogoutRedirectUri;
    }

    public String loginPath() {
        return loginPath;
    }

    public String callbackPath() {
        return callbackPath;
    }

    public String logoutPath() {
        return logoutPath;
    }

    public List<String> excludedPaths() {
        return excludedPaths;
    }

    public List<String> scopes() {
        return scopes;
    }

    public String defaultReturnPath() {
        return defaultReturnPath;
    }

    public String returnUrlParameter() {
        return returnUrlParameter;
    }

    public Duration refreshSkew() {
        return refreshSkew;
    }

    public BrainIdPermissionResolver permissionResolver() {
        return permissionResolver;
    }

    public BrainIdDataRequestResolver dataRequestResolver() {
        return dataRequestResolver;
    }

    public Clock clock() {
        return clock;
    }

    public boolean revokeOnLogout() {
        return revokeOnLogout;
    }

    public boolean redirectOnUnauthenticated() {
        return redirectOnUnauthenticated;
    }

    public boolean denyUnmappedPermissions() {
        return denyUnmappedPermissions;
    }

    public static final class Builder {

        private final BrainIdOidcOperations oidc;
        private final BrainIdPdpOperations pdp;
        private URI redirectUri;
        private URI postLogoutRedirectUri;
        private String loginPath = DEFAULT_LOGIN_PATH;
        private String callbackPath = DEFAULT_CALLBACK_PATH;
        private String logoutPath = DEFAULT_LOGOUT_PATH;
        private List<String> excludedPaths = List.of();
        private List<String> scopes = List.of("openid", "profile", "email");
        private String defaultReturnPath = "/";
        private String returnUrlParameter = "returnUrl";
        private Duration refreshSkew = Duration.ofSeconds(60);
        private BrainIdPermissionResolver permissionResolver;
        private BrainIdDataRequestResolver dataRequestResolver;
        private Clock clock = Clock.systemUTC();
        private boolean revokeOnLogout = true;
        private boolean redirectOnUnauthenticated = true;
        private boolean denyUnmappedPermissions = true;

        private Builder(BrainIdOidcOperations oidc, BrainIdPdpOperations pdp) {
            if (oidc == null) {
                throw new IllegalArgumentException("oidc is required");
            }
            if (pdp == null) {
                throw new IllegalArgumentException("pdp is required");
            }
            this.oidc = oidc;
            this.pdp = pdp;
        }

        public Builder redirectUri(URI redirectUri) {
            this.redirectUri = redirectUri;
            return this;
        }

        public Builder postLogoutRedirectUri(URI postLogoutRedirectUri) {
            this.postLogoutRedirectUri = postLogoutRedirectUri;
            return this;
        }

        public Builder loginPath(String loginPath) {
            this.loginPath = requirePath(loginPath, "loginPath");
            return this;
        }

        public Builder callbackPath(String callbackPath) {
            this.callbackPath = requirePath(callbackPath, "callbackPath");
            return this;
        }

        public Builder logoutPath(String logoutPath) {
            this.logoutPath = requirePath(logoutPath, "logoutPath");
            return this;
        }

        public Builder excludedPaths(List<String> excludedPaths) {
            if (excludedPaths == null) {
                throw new IllegalArgumentException("excludedPaths are required");
            }
            for (String path : excludedPaths) {
                requirePath(path, "excludedPath");
            }
            this.excludedPaths = List.copyOf(excludedPaths);
            return this;
        }

        public Builder scopes(List<String> scopes) {
            if (scopes == null || scopes.isEmpty()) {
                throw new IllegalArgumentException("scopes must not be empty");
            }
            this.scopes = List.copyOf(scopes);
            return this;
        }

        public Builder defaultReturnPath(String defaultReturnPath) {
            this.defaultReturnPath = requirePath(defaultReturnPath, "defaultReturnPath");
            return this;
        }

        public Builder returnUrlParameter(String returnUrlParameter) {
            this.returnUrlParameter = requireText(
                    returnUrlParameter, "returnUrlParameter");
            return this;
        }

        public Builder refreshSkew(Duration refreshSkew) {
            if (refreshSkew == null || refreshSkew.isNegative()) {
                throw new IllegalArgumentException("refreshSkew must not be negative");
            }
            this.refreshSkew = refreshSkew;
            return this;
        }

        public Builder permissionResolver(
                BrainIdPermissionResolver permissionResolver) {
            this.permissionResolver = permissionResolver;
            return this;
        }

        public Builder dataRequestResolver(
                BrainIdDataRequestResolver dataRequestResolver) {
            this.dataRequestResolver = dataRequestResolver;
            return this;
        }

        public Builder clock(Clock clock) {
            if (clock == null) {
                throw new IllegalArgumentException("clock is required");
            }
            this.clock = clock;
            return this;
        }

        public Builder revokeOnLogout(boolean revokeOnLogout) {
            this.revokeOnLogout = revokeOnLogout;
            return this;
        }

        public Builder redirectOnUnauthenticated(boolean redirectOnUnauthenticated) {
            this.redirectOnUnauthenticated = redirectOnUnauthenticated;
            return this;
        }

        public Builder denyUnmappedPermissions(boolean denyUnmappedPermissions) {
            this.denyUnmappedPermissions = denyUnmappedPermissions;
            return this;
        }

        public BrainIdSsoConfiguration build() {
            if (redirectUri == null || !redirectUri.isAbsolute()) {
                throw new IllegalArgumentException("redirectUri must be an absolute URI");
            }
            if (postLogoutRedirectUri != null && !postLogoutRedirectUri.isAbsolute()) {
                throw new IllegalArgumentException(
                        "postLogoutRedirectUri must be an absolute URI");
            }
            if (loginPath.equals(callbackPath)
                    || loginPath.equals(logoutPath)
                    || callbackPath.equals(logoutPath)) {
                throw new IllegalArgumentException(
                        "loginPath, callbackPath, and logoutPath must be distinct");
            }
            return new BrainIdSsoConfiguration(this);
        }

        private static String requirePath(String value, String name) {
            String path = requireText(value, name);
            if (!path.startsWith("/")) {
                throw new IllegalArgumentException(name + " must start with /");
            }
            return path;
        }

        private static String requireText(String value, String name) {
            if (value == null || value.isBlank()) {
                throw new IllegalArgumentException(name + " is required");
            }
            return value;
        }
    }
}
