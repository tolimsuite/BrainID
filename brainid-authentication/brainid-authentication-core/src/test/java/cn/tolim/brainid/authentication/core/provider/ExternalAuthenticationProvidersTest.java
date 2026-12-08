package cn.tolim.brainid.authentication.core.provider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;

import cn.tolim.brainid.authentication.core.error.AuthenticationErrorCodes;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.core.identity.external.ExternalIdentity;
import org.junit.jupiter.api.Test;

class ExternalAuthenticationProvidersTest {

    @Test
    void requiresRegisteredProvider() {
        FakeProvider feishu = new FakeProvider("feishu");
        ExternalAuthenticationProviders providers = new ExternalAuthenticationProviders(List.of(feishu));

        assertThat(providers.require("feishu")).isSameAs(feishu);
    }

    @Test
    void rejectsUnknownProvider() {
        ExternalAuthenticationProviders providers = new ExternalAuthenticationProviders(List.of());

        assertThatExceptionOfType(NotFoundException.class)
                .isThrownBy(() -> providers.require("feishu"))
                .satisfies(exception -> {
                    assertThat(exception.getCode()).isEqualTo(AuthenticationErrorCodes.UNKNOWN_AUTHENTICATION_PROVIDER);
                    assertThat(exception.getMessage()).isEqualTo("unknown authentication provider: feishu");
                });
    }

    @Test
    void rejectsDuplicateProviders() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ExternalAuthenticationProviders(
                        List.of(new FakeProvider("feishu"), new FakeProvider("feishu"))))
                .withMessage("duplicate authentication provider: feishu");
    }

    @Test
    void listsAllProviders() {
        ExternalAuthenticationProviders providers = new ExternalAuthenticationProviders(
                List.of(new FakeProvider("feishu"), new FakeProvider("dingtalk")));

        assertThat(providers.all()).hasSize(2);
    }

    private static final class FakeProvider implements ExternalAuthenticationProvider {

        private final String provider;

        private FakeProvider(String provider) {
            this.provider = provider;
        }

        @Override
        public String provider() {
            return provider;
        }

        @Override
        public String authorizationUrl(String state, String redirectUri) {
            return "https://example.com/" + provider;
        }

        @Override
        public ExternalIdentity authenticate(ExternalAuthenticationRequest request) {
            return new ExternalIdentity(provider, externId(request.code()));
        }

        private static String externId(String code) {
            return "external-" + code;
        }
    }
}