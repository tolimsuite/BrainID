package cn.tolim.brainid.protocol.saml2.service;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.Optional;

import cn.tolim.brainid.communal.logger.fields.LogFields;
import cn.tolim.brainid.protocol.core.domain.ProtocolSubject;
import cn.tolim.brainid.protocol.saml2.binding.PostBinding;
import cn.tolim.brainid.protocol.saml2.error.SamlErrorCodes;
import cn.tolim.brainid.protocol.saml2.error.SamlRequestException;
import cn.tolim.brainid.protocol.saml2.error.SamlResponderException;
import cn.tolim.brainid.protocol.saml2.error.SamlStatus;
import cn.tolim.brainid.protocol.saml2.request.SamlRequestStore;
import cn.tolim.brainid.protocol.saml2.response.SamlHtmlForm;
import cn.tolim.brainid.protocol.saml2.response.SamlLogoutRequestBuilder;
import cn.tolim.brainid.protocol.saml2.response.SamlMessage;
import cn.tolim.brainid.protocol.saml2.response.SamlResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

// Broadcast logout from the IdP to one service provider; the host page owns the trigger and its CSRF guard.
public final class SamlIdpInitiatedLogoutService {

    private static final Logger log = LoggerFactory.getLogger(SamlIdpInitiatedLogoutService.class);

    private final SamlClientDirectory directory;
    private final SamlSubjectResolver subjectResolver;
    private final SamlRequestStore requests;
    private final SamlLogoutRequestBuilder requestBuilder;
    private final SamlSessionTerminator sessionTerminator;

    public SamlIdpInitiatedLogoutService(
            SamlClientDirectory directory,
            SamlSubjectResolver subjectResolver,
            SamlRequestStore requests,
            SamlLogoutRequestBuilder requestBuilder,
            SamlSessionTerminator sessionTerminator) {
        this.directory = Objects.requireNonNull(directory, "directory must not be null");
        this.subjectResolver = Objects.requireNonNull(subjectResolver, "subjectResolver must not be null");
        this.requests = Objects.requireNonNull(requests, "requests must not be null");
        this.requestBuilder = Objects.requireNonNull(requestBuilder, "requestBuilder must not be null");
        this.sessionTerminator = Objects.requireNonNull(sessionTerminator, "sessionTerminator must not be null");
    }

    public SamlResult logout(long clientId, String relayState) {
        SamlClient client = directory.findByClientId(clientId)
                .orElseThrow(() -> new SamlRequestException(
                        SamlErrorCodes.CLIENT_UNKNOWN,
                        SamlStatus.REQUESTER,
                        "unknown SAML client: " + clientId));
        if (client.sloUrl() == null) {
            throw new SamlResponderException(
                    SamlErrorCodes.CLIENT_MISCONFIGURED,
                    "SAML client " + client.clientId() + " has no single logout service URL");
        }
        String state = RelayStates.requireValid(relayState);
        Optional<ProtocolSubject> subject = subjectResolver.currentSubject();
        if (subject.isEmpty()) {
            return new SamlResult.NoContent();
        }
        SamlMessage request = requestBuilder.build(client, subject.get().subjectId());
        requests.registerLogout(request.id(), client, state);
        sessionTerminator.terminateCurrentSession();
        log.info("saml logout initiated by the IdP {}", LogFields.of()
                .with("event", "saml_logout_initiated")
                .with("clientId", client.clientId())
                .with("outcome", "sent")
                .text());
        return new SamlResult.PostForm(SamlHtmlForm.post(
                URI.create(client.sloUrl()),
                SamlHtmlForm.SAML_REQUEST,
                PostBinding.encode(request.xml().getBytes(StandardCharsets.UTF_8)),
                state));
    }
}