package cn.tolim.brainid.communal.protocol.oauth20.dpop;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.apps.entity.ClientDetails;
import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants;
import jakarta.servlet.http.HttpServletRequest;
import org.apache.commons.lang3.StringUtils;

public interface DpopProofValidator {

    String DPOP_REQUIRED_ATTRIBUTE = "dpop_required";

    String validate(HttpServletRequest request, boolean required);

    default String validate(HttpServletRequest request, ClientDetails client) {
        return validate(request, isRequired(client));
    }

    static boolean isRequired(ClientDetails client) {
        Object required = client.getAdditionalInformation().get(DPOP_REQUIRED_ATTRIBUTE);
        return Boolean.TRUE.equals(required) || "true".equalsIgnoreCase(String.valueOf(required));
    }

    static String absoluteUri(HttpServletRequest request) {
        StringBuilder uri = new StringBuilder(request.getScheme())
                .append("://")
                .append(request.getServerName());
        int port = request.getServerPort();
        boolean defaultPort = ("http".equalsIgnoreCase(request.getScheme()) && port == 80)
                || ("https".equalsIgnoreCase(request.getScheme()) && port == 443);
        if (!defaultPort) {
            uri.append(':').append(port);
        }
        return uri.append(request.getRequestURI()).toString();
    }

    static DpopProofValidator disabled() {
        return (request, required) -> {
            if (required) {
                throw new ValidationException("INVALID_DPOP_PROOF",
                        "A DPoP proof is required for this client");
            }
            return null;
        };
    }

    static DpopProofValidator proofHeader(DpopProofVerifier verifier) {
        return (request, required) -> {
            String proof = request.getHeader(OAuth2Constants.DPOP.HEADER);
            if (StringUtils.isBlank(proof)) {
                if (required) {
                    throw new ValidationException("INVALID_DPOP_PROOF",
                            "A DPoP proof is required for this client");
                }
                return null;
            }
            return verifier.verify(proof, request.getMethod(), absoluteUri(request));
        };
    }
}