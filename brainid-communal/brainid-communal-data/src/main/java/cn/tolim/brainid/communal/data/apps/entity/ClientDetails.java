package cn.tolim.brainid.communal.data.apps.entity;

import org.springframework.security.core.GrantedAuthority;

import java.io.Serializable;
import java.util.Collection;
import java.util.Map;
import java.util.Set;

public interface ClientDetails extends Serializable {

    String getClientId();

    Set<String> getResourceIds();

    boolean isSecretRequired();

    String getClientSecret();

    boolean isScoped();

    Set<String> getScope();

    Set<String> getAuthorizedGrantTypes();

    Set<String> getRegisteredRedirectUri();

    Set<String> getPostLogoutRedirectUris();

    Collection<GrantedAuthority> getAuthorities();

    Integer getAccessTokenValiditySeconds();

    Integer getRefreshTokenValiditySeconds();

    boolean isAutoApprove(String scope);

    Map<String, Object> getAdditionalInformation();

    public String getIssuer();

    public String getAudience();

    public String getAlgorithm();

    public String getAlgorithmKey();

    public String getEncryptionMethod();

    public String getSignature();

    public String getSignatureKey();

    public String getApprovalPrompt();

    public String getSubject();

    public String getUserInfoResponse();

    public String getPkce();

    public String getProtocol();

    public String getInstId();


}
