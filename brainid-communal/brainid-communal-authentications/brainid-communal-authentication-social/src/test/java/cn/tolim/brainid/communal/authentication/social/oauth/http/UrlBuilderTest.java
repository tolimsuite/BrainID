package cn.tolim.brainid.communal.authentication.social.oauth.http;

import cn.tolim.brainid.communal.authentication.social.oauth.exception.AuthException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UrlBuilderTest {

    @Test
    void returnsBaseUrlWhenNoParametersExist() {
        assertThat(UrlBuilder.fromBaseUrl("https://example.com/callback").build())
                .isEqualTo("https://example.com/callback");
    }

    @Test
    void appendsParametersInInsertionOrder() {
        String url = UrlBuilder.fromBaseUrl("https://example.com/authorize")
                .queryParam("response_type", "code")
                .queryParam("client_id", "client")
                .queryParam("state", "abc")
                .build();

        assertThat(url).isEqualTo(
                "https://example.com/authorize?response_type=code&client_id=client&state=abc");
    }

    @Test
    void encodesParameterValuesOnDemand() {
        String url = UrlBuilder.fromBaseUrl("https://example.com/authorize")
                .queryParam("redirect_uri", "https://example.com/callback?a=1")
                .build(true);

        assertThat(url).isEqualTo(
                "https://example.com/authorize?redirect_uri=https%3A%2F%2Fexample.com%2Fcallback%3Fa%3D1");
    }

    @Test
    void appendsToExistingQueryString() {
        String url = UrlBuilder.fromBaseUrl("https://example.com/authorize?tenant=1")
                .queryParam("state", "abc")
                .build();

        assertThat(url).isEqualTo("https://example.com/authorize?tenant=1&state=abc");
    }

    @Test
    void rejectsBlankParameterName() {
        assertThatThrownBy(() -> UrlBuilder.fromBaseUrl("https://example.com").queryParam("", "value"))
                .isInstanceOf(AuthException.class)
                .hasMessageContaining("Parameter name");
    }
}
