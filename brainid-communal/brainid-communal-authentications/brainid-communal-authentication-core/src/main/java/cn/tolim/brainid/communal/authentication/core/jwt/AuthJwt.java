package cn.tolim.brainid.communal.authentication.core.jwt;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class AuthJwt implements Serializable {

    public static final String ACCESS_TOKEN = "access_token";
    public static final String REFRESH_TOKEN = "refresh_token";
    public static final String EXPIRES_IN = "expired";
    private static final long serialVersionUID = -914373258878811144L;
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    @Schema(name = "twoFactor", description = "二次认证类型")
    int twoFactor;
    private String ticket;
    private String type = "Bearer";
    private String token;
    @JsonProperty(REFRESH_TOKEN)
    private String refreshToken;
    @JsonProperty(EXPIRES_IN)
    private int expiresIn;
    private String remeberMe;
    private String id;
    private String name;
    private String username;
    private String displayName;
    private String email;
    private String instId;
    private String instName;
    private int passwordSetType;
    private List<String> authorities;

    public AuthJwt(String ticket, String type, String token, String refreshToken, int expiresIn, String remeberMe,
                   String id, String name, String username, String displayName, String email, String instId, String instName,
                   int passwordSetType, List<String> authorities) {
        super();
        this.ticket = ticket;
        this.type = type;
        this.token = token;
        this.refreshToken = refreshToken;
        this.expiresIn = expiresIn;
        this.remeberMe = remeberMe;
        this.id = id;
        this.name = name;
        this.username = username;
        this.displayName = displayName;
        this.email = email;
        this.instId = instId;
        this.instName = instName;
        this.passwordSetType = passwordSetType;
        this.authorities = authorities;
    }

    public AuthJwt(String token, Authentication authentication, int expiresIn, String refreshToken) {
        SignPrincipal principal = ((SignPrincipal) authentication.getPrincipal());

        this.token = token;
        this.expiresIn = expiresIn;
        this.refreshToken = refreshToken;

        this.ticket = principal.getSessionId();
        this.id = principal.getUserInfo().getId();
        this.username = principal.getUserInfo().getUsername();
        this.name = this.username;
        this.displayName = principal.getUserInfo().getDisplayName();
        this.email = principal.getUserInfo().getEmail();
        this.instId = principal.getUserInfo().getInstId();
        this.instName = principal.getUserInfo().getInstName();
        this.twoFactor = principal.getTwoFactor();
        this.authorities = new ArrayList<>();
        for (GrantedAuthority grantedAuthority : authentication.getAuthorities()) {
            this.authorities.add(grantedAuthority.getAuthority());
        }
    }

    public String getToken() {
        return token;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getInstId() {
        return instId;
    }

    public void setInstId(String instId) {
        this.instId = instId;
    }

    public String getInstName() {
        return instName;
    }

    public void setInstName(String instName) {
        this.instName = instName;
    }

    public List<String> getAuthorities() {
        return authorities;
    }

    public void setAuthorities(List<String> authorities) {
        this.authorities = authorities;
    }

    public String getTicket() {
        return ticket;
    }

    public void setTicket(String ticket) {
        this.ticket = ticket;
    }

    public int getPasswordSetType() {
        return passwordSetType;
    }

    public int getTwoFactor() {
        return twoFactor;
    }

    public void setPasswordSetType(int passwordSetType) {
        this.passwordSetType = passwordSetType;
    }

    public String getRemeberMe() {
        return remeberMe;
    }

    public void setRemeberMe(String remeberMe) {
        this.remeberMe = remeberMe;
    }

    public String getRefreshToken() {
        return refreshToken;
    }

    public void setRefreshToken(String refreshToken) {
        this.refreshToken = refreshToken;
    }

    public int getExpiresIn() {
        return expiresIn;
    }

    public void setExpiresIn(int expiresIn) {
        this.expiresIn = expiresIn;
    }

    @Override
    public String toString() {
        StringBuilder builder = new StringBuilder();
        builder.append("AuthJwt [token=");
        builder.append(token);
        builder.append(", type=");
        builder.append(type);
        builder.append(", id=");
        builder.append(id);
        builder.append(", username=");
        builder.append(username);
        builder.append(", displayName=");
        builder.append(displayName);
        builder.append(", email=");
        builder.append(email);
        builder.append(", instId=");
        builder.append(instId);
        builder.append(", instName=");
        builder.append(instName);
        builder.append(", authorities=");
        builder.append(authorities);
        builder.append("]");
        return builder.toString();
    }

}
