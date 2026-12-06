package cn.tolim.brainid.platform.sdk.core;

import org.junit.jupiter.api.Test;

import java.net.URI;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BrainIdCoreClientBuilderTest {

    @Test
    void appendsApiBasePathToServerRoot() {
        BrainIdCoreClient client = client("HTTP://localhost:8080/");

        assertThat(client.baseUri().toString())
                .isEqualTo("http://localhost:8080/apis/brainid.tolim.cn/v1alpha1/open/idm");
    }

    @Test
    void keepsBaseUriThatAlreadyContainsApiBasePath() {
        BrainIdCoreClient client =
                client("https://id.example.com/apis/brainid.tolim.cn/v1alpha1/open/idm/");

        assertThat(client.baseUri().toString())
                .isEqualTo("https://id.example.com/apis/brainid.tolim.cn/v1alpha1/open/idm");
    }

    @Test
    void rejectsSchemeOtherThanHttpOrHttps() {
        assertThatThrownBy(() -> client("ftp://localhost:8080"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("http or https");
    }

    @Test
    void rejectsRelativeBaseUri() {
        assertThatThrownBy(() -> client("/apis/brainid.tolim.cn/v1alpha1/open/idm"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("absolute");
    }

    @Test
    void rejectsBaseUriWithUserInfo() {
        assertThatThrownBy(() -> client("http://app:hunter2@localhost:8080"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("userinfo")
                .hasMessageNotContaining("hunter2");
    }

    @Test
    void rejectsUserInfoBeforeSchemeSoNoMessageEchoesTheCredential() {
        assertThatThrownBy(() -> client("ftp://app:hunter2@localhost:8080"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("userinfo")
                .hasMessageNotContaining("hunter2");
    }

    @Test
    void rejectsBaseUriWithQueryOrFragment() {
        assertThatThrownBy(() -> client("http://localhost:8080?tenant=a"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("query");
        assertThatThrownBy(() -> client("http://localhost:8080#fragment"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("query");
    }

    @Test
    void rejectsBlankCredentials() {
        assertThatThrownBy(() -> BrainIdCoreClient.builder()
                .baseUri(URI.create("http://localhost:8080"))
                .appId(" ")
                .appSecret("secret")
                .build())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("appId");
        assertThatThrownBy(() -> BrainIdCoreClient.builder()
                .baseUri(URI.create("http://localhost:8080"))
                .appId("order")
                .appSecret("")
                .build())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("appSecret");
    }

    @Test
    void rejectsAppIdContainingColon() {
        assertThatThrownBy(() -> BrainIdCoreClient.builder()
                .baseUri(URI.create("http://localhost:8080"))
                .appId("order:extra")
                .appSecret("secret")
                .build())
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("':'");
    }

    @Test
    void rejectsNonPositiveTimeouts() {
        assertThatThrownBy(() -> BrainIdCoreClient.builder().requestTimeout(Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("requestTimeout");
        assertThatThrownBy(() -> BrainIdCoreClient.builder().connectTimeout(Duration.ofSeconds(-1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("connectTimeout");
    }

    private static BrainIdCoreClient client(String baseUri) {
        return BrainIdCoreClient.builder()
                .baseUri(baseUri)
                .appId("order")
                .appSecret("secret")
                .build();
    }
}