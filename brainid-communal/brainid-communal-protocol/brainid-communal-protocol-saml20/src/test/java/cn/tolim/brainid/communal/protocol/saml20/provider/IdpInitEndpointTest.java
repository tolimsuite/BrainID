package cn.tolim.brainid.communal.protocol.saml20.provider;

import cn.tolim.brainid.communal.crypto.keystore.KeyStoreLoader;
import cn.tolim.brainid.communal.data.apps.entity.AppsSAML20Details;
import cn.tolim.brainid.communal.data.apps.service.AppsSaml20DetailsService;
import cn.tolim.brainid.communal.protocol.saml20.binding.BindingAdapter;
import cn.tolim.brainid.communal.protocol.saml20.binding.PostBindingAdapter;
import cn.tolim.brainid.communal.protocol.saml20.extract.ExtractRedirectBindingAdapter;
import cn.tolim.brainid.communal.protocol.saml20.extract.ExtractBindingAdapter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.servlet.ModelAndView;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class IdpInitEndpointTest {

    private AppsSaml20DetailsService detailsService;
    private SamlBindingAdapterFactory bindingAdapterFactory;
    private KeyStoreLoader keyStoreLoader;
    private AppsSAML20Details details;
    private MockHttpServletRequest request;

    @BeforeEach
    void setUp() {
        detailsService = mock(AppsSaml20DetailsService.class);
        bindingAdapterFactory = mock(SamlBindingAdapterFactory.class);
        keyStoreLoader = mock(KeyStoreLoader.class);
        details = new AppsSAML20Details();
        details.setId("app-1");
        details.setKeyStore(new byte[]{1, 2, 3});
        when(detailsService.get("app-1", true)).thenReturn(details);

        request = new MockHttpServletRequest();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void rejectsApplicationBeforeBuildingSAMLRequest() {
        IdpInitEndpoint endpoint = endpoint();
        SamlApplicationAccessGuard guard = mock(SamlApplicationAccessGuard.class);
        when(guard.isAllowed("app-1")).thenReturn(false);
        endpoint.setApplicationAccessGuard(guard);

        assertThatThrownBy(() -> endpoint.authorizeIdpInit(
                request, new MockHttpServletResponse(), "app-1"))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(bindingAdapterFactory, keyStoreLoader);
    }

    @Test
    void disabledEnforcementStillBuildsTheSAMLRequest() throws Exception {
        ExtractRedirectBindingAdapter extractor = mock(ExtractRedirectBindingAdapter.class);
        PostBindingAdapter bindingAdapter = mock(PostBindingAdapter.class);
        when(bindingAdapterFactory.redirectExtractor()).thenReturn(extractor);
        when(bindingAdapterFactory.postBindingAdapter()).thenReturn(bindingAdapter);
        when(keyStoreLoader.getKeystoreType()).thenReturn("JKS");
        IdpInitEndpoint endpoint = endpoint();
        endpoint.setApplicationAccessGuard(SamlApplicationAccessGuard.disabled());

        ModelAndView result = endpoint.authorizeIdpInit(
                request, new MockHttpServletResponse(), "app-1");

        assertThat(result.getViewName())
                .isEqualTo("forward:/apis/brainid.tolim.cn/v1alpha1/authz/saml20/authorize/assertion");
        verify(extractor).setSaml20Detail(details);
        verify(bindingAdapterFactory).postBindingAdapter();
    }

    private IdpInitEndpoint endpoint() {
        IdpInitEndpoint endpoint = new IdpInitEndpoint();
        ReflectionTestUtils.setField(endpoint, "saml20DetailsService", detailsService);
        endpoint.setBindingAdapterFactory(bindingAdapterFactory);
        endpoint.setKeyStoreLoader(keyStoreLoader);
        return endpoint;
    }
}
