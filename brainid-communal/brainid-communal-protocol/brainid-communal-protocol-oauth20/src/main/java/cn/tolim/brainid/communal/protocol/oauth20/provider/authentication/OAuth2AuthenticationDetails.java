package cn.tolim.brainid.communal.protocol.oauth20.provider.authentication;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import java.io.Serializable;

public class OAuth2AuthenticationDetails implements Serializable {

    public static final String ACCESS_TOKEN_VALUE = OAuth2AuthenticationDetails.class.getSimpleName() + ".ACCESS_TOKEN_VALUE";
    public static final String ACCESS_TOKEN_TYPE = OAuth2AuthenticationDetails.class.getSimpleName() + ".ACCESS_TOKEN_TYPE";
    private static final long serialVersionUID = -4809832298438307309L;
    private final String remoteAddress;

    private final String sessionId;

    private final String tokenValue;

    private final String tokenType;

    private final String display;

    private Object decodedDetails;

    public OAuth2AuthenticationDetails(HttpServletRequest request) {
        this.tokenValue = (String) request.getAttribute(ACCESS_TOKEN_VALUE);
        this.tokenType = (String) request.getAttribute(ACCESS_TOKEN_TYPE);
        this.remoteAddress = request.getRemoteAddr();

        HttpSession session = request.getSession(false);
        this.sessionId = (session != null) ? session.getId() : null;
        StringBuilder builder = new StringBuilder();
        if (remoteAddress != null) {
            builder.append("remoteAddress=").append(remoteAddress);
        }
        if (builder.length() > 1) {
            builder.append(", ");
        }
        if (sessionId != null) {
            builder.append("sessionId=<SESSION>");
            if (builder.length() > 1) {
                builder.append(", ");
            }
        }

        if (tokenType != null) {
            builder.append("tokenType=").append(this.tokenType);
        }
        if (tokenValue != null) {
            builder.append("tokenValue=<TOKEN>");
        }
        this.display = builder.toString();
    }

    public String getTokenValue() {
        return tokenValue;
    }

    public String getTokenType() {
        return tokenType;
    }

    public String getRemoteAddress() {
        return remoteAddress;
    }

    public String getSessionId() {
        return sessionId;
    }

    public Object getDecodedDetails() {
        return decodedDetails;
    }

    public void setDecodedDetails(Object decodedDetails) {
        this.decodedDetails = decodedDetails;
    }

    @Override
    public String toString() {
        return display;
    }

}
