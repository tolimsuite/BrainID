package cn.tolim.brainid.communal.protocol.oauth20.exchange;

import cn.tolim.brainid.communal.protocol.oauth20.common.OAuth2Constants;
import cn.tolim.brainid.communal.protocol.oauth20.common.exceptions.InvalidRequestException;
import cn.tolim.brainid.communal.protocol.oauth20.provider.TokenRequest;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TokenExchangeRequestTest {

    @Test
    void accessTokenSubjectIsAccepted() {
        TokenExchangeRequest request = TokenExchangeRequest.from(tokenRequest(
                "subject-token",
                OAuth2Constants.PARAMETER.TOKEN_TYPE_ACCESS_TOKEN,
                OAuth2Constants.PARAMETER.TOKEN_TYPE_ACCESS_TOKEN));

        assertThat(request.subjectToken()).isEqualTo("subject-token");
        assertThat(request.subjectTokenType())
                .isEqualTo(OAuth2Constants.PARAMETER.TOKEN_TYPE_ACCESS_TOKEN);
        assertThat(request.requestedTokenType())
                .isEqualTo(OAuth2Constants.PARAMETER.TOKEN_TYPE_ACCESS_TOKEN);
        assertThat(request.audience()).isEqualTo("https://api.example");
    }

    @Test
    void missingSubjectTokenIsRejected() {
        TokenRequest tokenRequest = tokenRequest(
                null,
                OAuth2Constants.PARAMETER.TOKEN_TYPE_ACCESS_TOKEN,
                OAuth2Constants.PARAMETER.TOKEN_TYPE_ACCESS_TOKEN);

        assertThatThrownBy(() -> TokenExchangeRequest.from(tokenRequest))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("subject_token");
    }

    @Test
    void refreshTokenSubjectTypeIsRejected() {
        TokenRequest tokenRequest = tokenRequest(
                "subject-token",
                "urn:ietf:params:oauth:token-type:refresh_token",
                OAuth2Constants.PARAMETER.TOKEN_TYPE_ACCESS_TOKEN);

        assertThatThrownBy(() -> TokenExchangeRequest.from(tokenRequest))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("subject tokens");
    }

    @Test
    void idTokenRequestedTypeIsRejected() {
        TokenRequest tokenRequest = tokenRequest(
                "subject-token",
                OAuth2Constants.PARAMETER.TOKEN_TYPE_ACCESS_TOKEN,
                "urn:ietf:params:oauth:token-type:id_token");

        assertThatThrownBy(() -> TokenExchangeRequest.from(tokenRequest))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("requested tokens");
    }

    @Test
    void requestedTypeDefaultsToAccessToken() {
        TokenRequest tokenRequest = tokenRequest(
                "subject-token",
                OAuth2Constants.PARAMETER.TOKEN_TYPE_ACCESS_TOKEN,
                null);

        assertThat(TokenExchangeRequest.from(tokenRequest).requestedTokenType())
                .isEqualTo(OAuth2Constants.PARAMETER.TOKEN_TYPE_ACCESS_TOKEN);
    }

    private TokenRequest tokenRequest(String subjectToken, String subjectTokenType,
                                      String requestedTokenType) {
        Map<String, String> parameters = new HashMap<>();
        parameters.put(OAuth2Constants.PARAMETER.GRANT_TYPE,
                OAuth2Constants.PARAMETER.GRANT_TYPE_TOKEN_EXCHANGE);
        if (subjectToken != null) {
            parameters.put(OAuth2Constants.PARAMETER.SUBJECT_TOKEN, subjectToken);
        }
        if (subjectTokenType != null) {
            parameters.put(OAuth2Constants.PARAMETER.SUBJECT_TOKEN_TYPE, subjectTokenType);
        }
        if (requestedTokenType != null) {
            parameters.put(OAuth2Constants.PARAMETER.REQUESTED_TOKEN_TYPE, requestedTokenType);
        }
        parameters.put(OAuth2Constants.PARAMETER.AUDIENCE, "https://api.example");
        parameters.put(OAuth2Constants.PARAMETER.SCOPE, "openid");
        return new TokenRequest(parameters, "client-1", Set.of("openid"),
                OAuth2Constants.PARAMETER.GRANT_TYPE_TOKEN_EXCHANGE);
    }
}