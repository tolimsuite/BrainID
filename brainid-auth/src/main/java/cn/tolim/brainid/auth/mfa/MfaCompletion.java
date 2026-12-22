package cn.tolim.brainid.auth.mfa;

import org.springframework.security.core.Authentication;

public record MfaCompletion(Authentication authentication, boolean rememberMe) {}
