package cn.tolim.brainid.communal.protocol.oauth20.exchange;

import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.InvalidRequestException;
import cn.tolim.brainid.communal.protocol.oauth20.provider.TokenRequest;
import org.apache.commons.lang3.StringUtils;

import java.util.Map;

public record TokenExchangeRequest(
        String subjectToken,
        String subjectTokenType,
        String requestedTokenType,
        String audience) {

    public static TokenExchangeRequest from(TokenRequest tokenRequest) {
        Map<String, String> parameters = tokenRequest.getRequestParameters();
        String subjectToken = parameters.get(OAuth2Constants.PARAMETER.SUBJECT_TOKEN);
        if (StringUtils.isBlank(subjectToken)) {
            throw new InvalidRequestException("The subject_token is required");
        }
        String subjectTokenType = parameters.get(OAuth2Constants.PARAMETER.SUBJECT_TOKEN_TYPE);
        if (!OAuth2Constants.PARAMETER.TOKEN_TYPE_ACCESS_TOKEN.equals(subjectTokenType)) {
            throw new InvalidRequestException("Only access_token subject tokens are supported");
        }
        String requestedTokenType = parameters.get(OAuth2Constants.PARAMETER.REQUESTED_TOKEN_TYPE);
        if (StringUtils.isNotBlank(requestedTokenType)
                && !OAuth2Constants.PARAMETER.TOKEN_TYPE_ACCESS_TOKEN.equals(requestedTokenType)) {
            throw new InvalidRequestException("Only access_token requested tokens are supported");
        }
        return new TokenExchangeRequest(
                subjectToken,
                subjectTokenType,
                StringUtils.defaultIfBlank(requestedTokenType,
                        OAuth2Constants.PARAMETER.TOKEN_TYPE_ACCESS_TOKEN),
                parameters.get(OAuth2Constants.PARAMETER.AUDIENCE));
    }
}