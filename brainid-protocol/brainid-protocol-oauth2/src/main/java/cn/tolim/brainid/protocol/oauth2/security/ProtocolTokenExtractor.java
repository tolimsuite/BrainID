package cn.tolim.brainid.protocol.oauth2.security;

import jakarta.servlet.http.HttpServletRequest;

@FunctionalInterface
public interface ProtocolTokenExtractor {

    String extract(HttpServletRequest request);
}