package cn.tolim.brainid.communal.protocol.saml20.provider;

import cn.tolim.brainid.communal.crypto.keystore.KeyStoreLoader;
import cn.tolim.brainid.communal.data.apps.entity.AppsSAML20Details;
import cn.tolim.brainid.communal.data.apps.service.AppsSaml20DetailsService;
import cn.tolim.brainid.communal.protocol.saml20.extract.ExtractBindingAdapter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class SingleSignOnEndpointTest {

    private AppsSaml20DetailsService detailsService;
    private AppsSAML20Details details;
    private ExtractBindingAdapter extractor;

    @BeforeEach
    void setUp() {
        RequestContextHolder.setRequestAttributes(
                new ServletRequestAttributes(new MockHttpServletRequest()));
        detailsService = mock(AppsSaml20DetailsService.class);
        details = new AppsSAML20Details();
        details.setId("app-1");
        when(detailsService.get("app-1", true)).thenReturn(details);
        extractor = mock(ExtractBindingAdapter.class);
        when(extractor.getKeyStoreLoader()).thenReturn(mock(KeyStoreLoader.class));
    }

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void rejectsSPInitiatedRequestBeforeExtractingSAMLMessage() {
        SingleSignOnEndpoint endpoint = endpoint();
        SamlApplicationAccessGuard guard = mock(SamlApplicationAccessGuard.class);
        when(guard.isAllowed("app-1")).thenReturn(false);
        endpoint.setApplicationAccessGuard(guard);

        assertThatThrownBy(() -> endpoint.extractSaml20Detail(extractor, "app-1"))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(extractor);
    }

    @Test
    void disabledEnforcementContinuesToConfigureTheExtractor() throws Exception {
        SingleSignOnEndpoint endpoint = endpoint();
        endpoint.setApplicationAccessGuard(SamlApplicationAccessGuard.disabled());

        endpoint.extractSaml20Detail(extractor, "app-1");

        org.mockito.Mockito.verify(extractor).setSaml20Detail(details);
        org.mockito.Mockito.verify(extractor)
                .buildSecurityPolicyResolver(details.getKeyStore(), details.getFileType());
    }

    private SingleSignOnEndpoint endpoint() {
        SingleSignOnEndpoint endpoint = new SingleSignOnEndpoint();
        ReflectionTestUtils.setField(endpoint, "saml20DetailsService", detailsService);
        return endpoint;
    }
}
