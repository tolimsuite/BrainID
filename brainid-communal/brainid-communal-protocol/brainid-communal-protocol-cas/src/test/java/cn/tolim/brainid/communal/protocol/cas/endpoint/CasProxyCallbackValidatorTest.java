package cn.tolim.brainid.communal.protocol.cas.endpoint;

import cn.tolim.brainid.communal.data.apps.entity.AppsCasDetails;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CasProxyCallbackValidatorTest {

    @Test
    void acceptsRegisteredCallback() throws Exception {
        AppsCasDetails details = registeredService();

        assertThat(CasProxyCallbackValidator.validate(
                "https://service.example/cas/callback", details).toString())
                .isEqualTo("https://service.example/cas/callback");
    }

    @Test
    void rejectsUnregisteredCallbackPathOnRegisteredOrigin() {
        AppsCasDetails details = registeredService();

        assertThatThrownBy(() -> CasProxyCallbackValidator.validate(
                "https://service.example/cas/proxyCallback", details))
                .isInstanceOf(SecurityException.class);
    }

    @Test
    void rejectsMetadataServiceAndUnknownHosts() {
        AppsCasDetails details = registeredService();

        assertThatThrownBy(() -> CasProxyCallbackValidator.validate(
                "https://169.254.169.254/latest/meta-data", details))
                .isInstanceOf(SecurityException.class);
        assertThatThrownBy(() -> CasProxyCallbackValidator.validate(
                "https://attacker.example/callback", details))
                .isInstanceOf(SecurityException.class);
    }

    @Test
    void rejectsInsecureOrAmbiguousCallbacks() {
        AppsCasDetails details = registeredService();

        assertThatThrownBy(() -> CasProxyCallbackValidator.validate(
                "http://service.example/cas/proxyCallback", details))
                .isInstanceOf(SecurityException.class);
        assertThatThrownBy(() -> CasProxyCallbackValidator.validate(
                "https://user@service.example/cas/proxyCallback", details))
                .isInstanceOf(SecurityException.class);
        assertThatThrownBy(() -> CasProxyCallbackValidator.validate(
                "https://service.example:8443/cas/proxyCallback", details))
                .isInstanceOf(SecurityException.class);
        assertThatThrownBy(() -> CasProxyCallbackValidator.validate(
                "https://service.example/cas/proxyCallback?next=attacker", details))
                .isInstanceOf(SecurityException.class);
    }

    @Test
    void rejectsCallbackSchemeThatDiffersFromRegisteredOrigin() {
        AppsCasDetails details = registeredService();
        details.setCallbackUrl("http://service.example:8443/cas/callback");

        assertThatThrownBy(() -> CasProxyCallbackValidator.validate(
                "https://service.example:8443/cas/proxyCallback", details))
                .isInstanceOf(SecurityException.class);
    }

    private AppsCasDetails registeredService() {
        AppsCasDetails details = new AppsCasDetails();
        details.setService("https://service.example/cas/login");
        details.setCallbackUrl("https://service.example/cas/callback");
        return details;
    }
}
