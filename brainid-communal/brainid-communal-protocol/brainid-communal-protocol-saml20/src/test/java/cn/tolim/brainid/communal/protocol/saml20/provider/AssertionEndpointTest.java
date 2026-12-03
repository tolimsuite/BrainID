package cn.tolim.brainid.communal.protocol.saml20.provider;

import cn.tolim.brainid.communal.data.apps.entity.AppsSAML20Details;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.protocol.saml20.binding.BindingAdapter;
import cn.tolim.brainid.communal.protocol.saml20.saml.AuthnRequestInfo;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AssertionEndpointTest {

    @Test
    void rejectsApplicationBeforeGeneratingAssertion() {
        AppsSAML20Details details = new AppsSAML20Details();
        details.setId("app-1");
        BindingAdapter bindingAdapter = mock(BindingAdapter.class);
        when(bindingAdapter.getSaml20Details()).thenReturn(details);
        when(bindingAdapter.getAuthnRequestInfo())
                .thenReturn(new AuthnRequestInfo("https://sp.example/acs", "request-1"));
        AuthnResponseGenerator responseGenerator = mock(AuthnResponseGenerator.class);

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.getSession().setAttribute(
                WebConstants.AUTHORIZE_SIGN_ON_APP_SAMLV20_ADAPTER, bindingAdapter);
        AssertionEndpoint endpoint = new AssertionEndpoint();
        endpoint.authnResponseGenerator = responseGenerator;
        SamlApplicationAccessGuard guard = mock(SamlApplicationAccessGuard.class);
        when(guard.isAllowed("app-1")).thenReturn(false);
        endpoint.setApplicationAccessGuard(guard);

        assertThatThrownBy(() -> endpoint.assertion(
                request, new MockHttpServletResponse(), null))
                .isInstanceOf(AccessDeniedException.class);
        verifyNoInteractions(responseGenerator);
    }
}
