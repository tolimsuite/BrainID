package cn.tolim.brainid.communal.protocol.saml20.provider;

import cn.tolim.brainid.communal.crypto.keystore.KeyStoreLoader;
import cn.tolim.brainid.communal.data.apps.entity.AppsSAML20Details;
import cn.tolim.brainid.communal.data.apps.service.AppsSaml20DetailsService;
import cn.tolim.brainid.communal.data.jpa.query.Query;
import cn.tolim.brainid.communal.protocol.saml20.extract.ExtractRedirectBindingAdapter;
import cn.tolim.brainid.communal.protocol.saml20.xml.SAML2ValidatorSuite;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.opensaml.common.binding.BasicSAMLMessageContext;
import org.opensaml.common.binding.SAMLMessageContext;
import org.opensaml.saml2.core.Issuer;
import org.opensaml.saml2.core.LogoutRequest;
import org.opensaml.xml.security.SecurityException;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.ModelAndView;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LogoutSamlEndpointTest {

    private static final String ISSUER = "https://sp.example/metadata";
    private static final String DESTINATION =
            "http://localhost/apis/brainid.tolim.cn/v1alpha1/logout/saml";

    private AppsSAML20Details saml20Details;
    private AppsSaml20DetailsService saml20DetailsService;
    private SAML2ValidatorSuite validatorSuite;
    private LogoutRequest logoutRequest;

    @BeforeEach
    void setUp() {
        saml20Details = new AppsSAML20Details();
        saml20Details.setId("app-1");
        saml20Details.setEntityId(ISSUER);
        saml20Details.setKeyStore(new byte[]{1, 2, 3});

        Issuer issuer = mock(Issuer.class);
        when(issuer.getValue()).thenReturn(ISSUER);
        logoutRequest = mock(LogoutRequest.class);
        when(logoutRequest.getIssuer()).thenReturn(issuer);
        when(logoutRequest.getDestination()).thenReturn(DESTINATION);
        when(logoutRequest.getID()).thenReturn("logout-1");

        saml20DetailsService = mock(AppsSaml20DetailsService.class);
        validatorSuite = mock(SAML2ValidatorSuite.class);
    }

    @Test
    void verifiesRedirectSignatureBeforeAcceptingLogout() throws Exception {
        RecordingAdapter adapter = new RecordingAdapter(logoutRequest, ISSUER, true);
        when(saml20DetailsService.query(any(Query.class))).thenReturn(List.of(saml20Details));
        LogoutSamlEndpoint endpoint = endpoint(adapter);

        ModelAndView result = endpoint.samlRedirectLogout(request(), new MockHttpServletResponse());

        assertThat(adapter.extractCalls).isEqualTo(2);
        assertThat(adapter.saml20Detail).isSameAs(saml20Details);
        assertThat(adapter.policyConfigured).isTrue();
        assertThat(result.getViewName()).startsWith("forward:/apis/brainid.tolim.cn/v1alpha1/force/logout");
    }

    @Test
    void rejectsLogoutWhenRedirectSignatureWasNotVerified() {
        RecordingAdapter adapter = new RecordingAdapter(logoutRequest, ISSUER, false);
        when(saml20DetailsService.query(any(Query.class))).thenReturn(List.of(saml20Details));
        LogoutSamlEndpoint endpoint = endpoint(adapter);

        assertThatThrownBy(() -> endpoint.samlRedirectLogout(request(), new MockHttpServletResponse()))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(exception -> ((ResponseStatusException) exception).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void rejectsLogoutForAnUnregisteredIssuer() {
        RecordingAdapter adapter = new RecordingAdapter(logoutRequest, ISSUER, true);
        when(saml20DetailsService.query(any(Query.class))).thenReturn(List.of());
        LogoutSamlEndpoint endpoint = endpoint(adapter);

        assertThatThrownBy(() -> endpoint.samlRedirectLogout(request(), new MockHttpServletResponse()))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(exception -> ((ResponseStatusException) exception).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void rejectsLogoutWhoseDestinationDoesNotMatchTheRecipient() {
        when(logoutRequest.getDestination()).thenReturn(
                "http://localhost/apis/brainid.tolim.cn/v1alpha1/force/logout");
        RecordingAdapter adapter = new RecordingAdapter(logoutRequest, ISSUER, true);
        when(saml20DetailsService.query(any(Query.class))).thenReturn(List.of(saml20Details));
        LogoutSamlEndpoint endpoint = endpoint(adapter);

        assertThatThrownBy(() -> endpoint.samlRedirectLogout(request(), new MockHttpServletResponse()))
                .isInstanceOf(ResponseStatusException.class)
                .extracting(exception -> ((ResponseStatusException) exception).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    private LogoutSamlEndpoint endpoint(RecordingAdapter adapter) {
        SamlBindingAdapterFactory factory = mock(SamlBindingAdapterFactory.class);
        when(factory.redirectExtractor()).thenReturn(adapter);
        LogoutSamlEndpoint endpoint = new LogoutSamlEndpoint();
        endpoint.setBindingAdapterFactory(factory);
        endpoint.setValidatorSuite(validatorSuite);
        endpoint.setSaml20DetailsService(saml20DetailsService);
        return endpoint;
    }

    private MockHttpServletRequest request() {
        MockHttpServletRequest request =
                new MockHttpServletRequest("GET", "/apis/brainid.tolim.cn/v1alpha1/logout/saml");
        request.setScheme("http");
        request.setServerName("localhost");
        request.setServerPort(80);
        return request;
    }

    private static final class RecordingAdapter extends ExtractRedirectBindingAdapter {
        private final LogoutRequest logoutRequest;
        private final String issuer;
        private final boolean authenticated;
        private int extractCalls;
        private boolean policyConfigured;
        private AppsSAML20Details saml20Detail;

        private RecordingAdapter(LogoutRequest logoutRequest, String issuer, boolean authenticated) {
            super(null);
            this.logoutRequest = logoutRequest;
            this.issuer = issuer;
            this.authenticated = authenticated;
            setKeyStoreLoader(new KeyStoreLoader());
        }

        @Override
        @SuppressWarnings("rawtypes")
        public SAMLMessageContext extractSAMLMessageContext(HttpServletRequest request)
                throws SecurityException {
            extractCalls++;
            if (extractCalls == 2 && (!policyConfigured || saml20Detail == null)) {
                throw new SecurityException("Redirect signature policy was not configured.");
            }
            BasicSAMLMessageContext context = new BasicSAMLMessageContext();
            context.setInboundSAMLMessage(logoutRequest);
            context.setInboundMessageIssuer(issuer);
            context.setInboundSAMLMessageAuthenticated(extractCalls == 2 && authenticated);
            return context;
        }

        @Override
        public void buildSecurityPolicyResolver(byte[] trustKeyStore, String keyStoreType) {
            if (trustKeyStore != null && trustKeyStore.length > 0) {
                policyConfigured = true;
            }
        }

        @Override
        public void setSaml20Detail(AppsSAML20Details saml20Detail) {
            this.saml20Detail = saml20Detail;
        }
    }
}
