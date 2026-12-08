package cn.tolim.brainid.protocol.oauth2.config;

import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationServerMetadata;

public interface OAuth2ServerMetadataCustomizer {

    void customize(OAuth2AuthorizationServerMetadata.Builder builder);
}