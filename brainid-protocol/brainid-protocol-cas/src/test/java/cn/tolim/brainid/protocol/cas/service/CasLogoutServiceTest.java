package cn.tolim.brainid.protocol.cas.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.net.URI;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.protocol.cas.FakeCasServiceCatalog;
import cn.tolim.brainid.protocol.cas.FakeCasSessionRevoker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CasLogoutServiceTest {

    private static final URI REGISTERED_SERVICE = URI.create("https://app.example.com/home");

    private final FakeCasSessionRevoker revoker = new FakeCasSessionRevoker();
    private final FakeCasServiceCatalog catalog = new FakeCasServiceCatalog();

    @BeforeEach
    void setUp() {
        catalog.register(REGISTERED_SERVICE.toString());
    }

    @Test
    void revokesSessionAndRedirectsToRegisteredService() {
        revoker.setLoginId("42");
        CasLogoutService service = new CasLogoutService(revoker, catalog, null);

        assertThat(service.logout(REGISTERED_SERVICE.toString())).contains(REGISTERED_SERVICE);
        assertThat(revoker.revocations()).isEqualTo(1);
    }

    @Test
    void fallsBackToDefaultServiceWithoutServiceParameter() {
        URI defaultService = URI.create("https://app.example.com/signed-out");
        CasLogoutService service = new CasLogoutService(revoker, catalog, defaultService);

        assertThat(service.logout(null)).contains(defaultService);
        assertThat(service.logout(" ")).contains(defaultService);
        assertThat(revoker.revocations()).isEqualTo(2);
    }

    @Test
    void returnsNoTargetWithoutServiceOrDefault() {
        CasLogoutService service = new CasLogoutService(revoker, catalog, null);

        assertThat(service.logout(null)).isEmpty();
        assertThat(revoker.revocations()).isEqualTo(1);
    }

    @Test
    void rejectsUnregisteredServiceAfterRevokingSession() {
        CasLogoutService service = new CasLogoutService(revoker, catalog, null);

        assertThatExceptionOfType(ValidationException.class)
                .isThrownBy(() -> service.logout("https://evil.example.com/home"))
                .withMessage("service is not registered");
        assertThat(revoker.revocations()).isEqualTo(1);
    }

    @Test
    void rejectsMalformedService() {
        CasLogoutService service = new CasLogoutService(revoker, catalog, null);

        assertThatExceptionOfType(ValidationException.class)
                .isThrownBy(() -> service.logout("/home"))
                .withMessageContaining("service parameter must be an absolute http(s) URL");
    }
}