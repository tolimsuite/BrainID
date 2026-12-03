package cn.tolim.brainid.communal.protocol.saml20.provider;

import org.junit.jupiter.api.Test;
import org.opensaml.xml.security.SecurityException;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SamlDestinationValidatorTest {

    @Test
    void acceptsDestinationMatchingRecipientOriginAndPath() throws Exception {
        MockHttpServletRequest request = request();

        assertThat(SamlDestinationValidator.validate(
                "https://auth.brainid.example/logout/saml", request).toString())
                .isEqualTo("https://auth.brainid.example/logout/saml");
    }

    @Test
    void rejectsExternalAndMismatchedDestinations() {
        MockHttpServletRequest request = request();

        assertThatThrownBy(() -> SamlDestinationValidator.validate(
                "https://attacker.example/logout/saml", request))
                .isInstanceOf(SecurityException.class);
        assertThatThrownBy(() -> SamlDestinationValidator.validate(
                "http://auth.brainid.example/logout/saml", request))
                .isInstanceOf(SecurityException.class);
        assertThatThrownBy(() -> SamlDestinationValidator.validate(
                "https://auth.brainid.example/other", request))
                .isInstanceOf(SecurityException.class);
        assertThatThrownBy(() -> SamlDestinationValidator.validate(
                "https://auth.brainid.example/force/logout", request))
                .isInstanceOf(SecurityException.class);
        assertThatThrownBy(() -> SamlDestinationValidator.validate(
                "https://auth.brainid.example/force/logout/extra", request))
                .isInstanceOf(SecurityException.class);
        assertThatThrownBy(() -> SamlDestinationValidator.validate(
                "https://user@auth.brainid.example/logout/saml", request))
                .isInstanceOf(SecurityException.class);
        assertThatThrownBy(() -> SamlDestinationValidator.validate(
                "https://auth.brainid.example:8443/force/logout", request))
                .isInstanceOf(SecurityException.class);
        assertThatThrownBy(() -> SamlDestinationValidator.validate(
                "https://auth.brainid.example/force/logout?next=attacker", request))
                .isInstanceOf(SecurityException.class);
    }

    private MockHttpServletRequest request() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/logout/saml");
        request.setScheme("https");
        request.setServerName("auth.brainid.example");
        request.setServerPort(443);
        return request;
    }
}
