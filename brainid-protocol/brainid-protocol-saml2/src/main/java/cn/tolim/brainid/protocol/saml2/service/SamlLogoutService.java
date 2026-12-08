package cn.tolim.brainid.protocol.saml2.service;

import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;

import cn.tolim.brainid.communal.logger.fields.LogFields;
import cn.tolim.brainid.protocol.saml2.config.SamlProperties;
import cn.tolim.brainid.protocol.saml2.error.SamlErrorCodes;
import cn.tolim.brainid.protocol.saml2.error.SamlRequestException;
import cn.tolim.brainid.protocol.saml2.error.SamlResponderException;
import cn.tolim.brainid.protocol.saml2.error.SamlStatus;
import cn.tolim.brainid.protocol.saml2.request.SamlLogoutRequest;
import cn.tolim.brainid.protocol.saml2.request.SamlLogoutRequestParser;
import cn.tolim.brainid.protocol.saml2.request.SamlLogoutResponse;
import cn.tolim.brainid.protocol.saml2.request.SamlLogoutResponseParser;
import cn.tolim.brainid.protocol.saml2.request.SamlRequestStore;
import cn.tolim.brainid.protocol.saml2.response.SamlLogoutResponseBuilder;
import cn.tolim.brainid.protocol.saml2.response.SamlResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.w3c.dom.Element;

public final class SamlLogoutService {

    private static final Logger log = LoggerFactory.getLogger(SamlLogoutService.class);

    private final SamlProperties properties;
    private final SamlClientDirectory directory;
    private final SamlLogoutRequestParser requestParser;
    private final SamlLogoutResponseParser responseParser;
    private final SamlRequestSignatureVerifier signatureVerifier;
    private final SamlSessionTerminator sessionTerminator;
    private final SamlLogoutResponseBuilder responseBuilder;
    private final SamlRequestStore requests;
    private final Clock clock;

    public SamlLogoutService(
            SamlProperties properties,
            SamlClientDirectory directory,
            SamlLogoutRequestParser requestParser,
            SamlLogoutResponseParser responseParser,
            SamlRequestSignatureVerifier signatureVerifier,
            SamlSessionTerminator sessionTerminator,
            SamlLogoutResponseBuilder responseBuilder,
            SamlRequestStore requests,
            Clock clock) {
        this.properties = Objects.requireNonNull(properties, "properties must not be null");
        this.directory = Objects.requireNonNull(directory, "directory must not be null");
        this.requestParser = Objects.requireNonNull(requestParser, "requestParser must not be null");
        this.responseParser = Objects.requireNonNull(responseParser, "responseParser must not be null");
        this.signatureVerifier = Objects.requireNonNull(signatureVerifier, "signatureVerifier must not be null");
        this.sessionTerminator = Objects.requireNonNull(sessionTerminator, "sessionTerminator must not be null");
        this.responseBuilder = Objects.requireNonNull(responseBuilder, "responseBuilder must not be null");
        this.requests = Objects.requireNonNull(requests, "requests must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public SamlResult logout(SamlLogoutInput input) {
        if (input.samlResponse() != null && !input.samlResponse().isBlank()) {
            return complete(input);
        }
        if (input.samlRequest() == null || input.samlRequest().isBlank()) {
            throw SamlRequestException.invalid("SAMLRequest or SAMLResponse is required");
        }
        SamlLogoutRequest request = requestParser.parse(input.binding(), input.samlRequest());
        SamlClient client = requireClient(request.issuer());
        requireDestination(request.destination());
        requireNotExpired(request);
        requireVerifiedSignature(client, request.signed(), request.document().getDocumentElement(), input);
        URI sloEndpoint = requireSloEndpoint(client);
        String relayState = RelayStates.requireValid(input.relayState());
        requests.claimLogout(request.id(), client, relayState);
        sessionTerminator.terminateCurrentSession();
        log.info("saml logout completed {}", LogFields.of()
                .with("event", "saml_logout")
                .with("clientId", client.clientId())
                .with("outcome", "logged_out")
                .text());
        String response = responseBuilder.build(client, request.id());
        return SamlMessageDelivery.deliver(input.binding(), sloEndpoint, response, relayState);
    }

    private SamlResult complete(SamlLogoutInput input) {
        SamlLogoutResponse response = responseParser.parse(input.binding(), input.samlResponse());
        SamlClient client = requireClient(response.issuer());
        requireDestination(response.destination());
        requireVerifiedSignature(client, response.signed(), response.document().getDocumentElement(), input);
        if (response.inResponseTo() == null) {
            throw SamlRequestException.invalid("LogoutResponse has no InResponseTo");
        }
        requests.completeLogout(client, response.inResponseTo());
        log.info("saml logout confirmed by a service provider {}", LogFields.of()
                .with("event", "saml_logout_response")
                .with("clientId", client.clientId())
                .with("status", Objects.requireNonNullElse(response.statusCode(), "unknown"))
                .with("outcome", "completed")
                .text());
        return new SamlResult.NoContent();
    }

    private SamlClient requireClient(String entityId) {
        return directory.findByEntityId(entityId)
                .orElseThrow(() -> new SamlRequestException(
                        SamlErrorCodes.CLIENT_UNKNOWN,
                        SamlStatus.REQUESTER,
                        "unknown SAML service provider: " + entityId));
    }

    private void requireDestination(String destination) {
        if (destination == null) {
            return;
        }
        String expected = properties.sloUri().toString();
        if (!expected.equals(destination)) {
            throw SamlRequestException.invalid(
                    "SAML logout Destination does not match the IdP SLO endpoint " + expected);
        }
    }

    private void requireNotExpired(SamlLogoutRequest request) {
        Instant now = clock.instant();
        if (request.notOnOrAfter() != null && request.notOnOrAfter().isBefore(now.minus(properties.clockSkew()))) {
            throw new SamlRequestException(
                    SamlErrorCodes.REQUEST_EXPIRED, SamlStatus.REQUESTER, "LogoutRequest has expired");
        }
        if (request.issueInstant() != null && request.issueInstant().isBefore(now.minus(properties.requestTtl()))) {
            throw new SamlRequestException(
                    SamlErrorCodes.REQUEST_EXPIRED, SamlStatus.REQUESTER, "LogoutRequest has expired");
        }
    }

    private void requireVerifiedSignature(
            SamlClient client, boolean signedInXml, Element signedDocumentRoot, SamlLogoutInput input) {
        if (input.signed()) {
            signatureVerifier.verifyRedirect(client, input.rawQuery(), input.signature(), input.sigAlg());
            return;
        }
        if (signedInXml) {
            signatureVerifier.verifyXml(client, signedDocumentRoot);
            return;
        }
        if (properties.requireSignedAuthnRequest() || client.requireSignedRequest()) {
            throw new SamlRequestException(
                    SamlErrorCodes.SIGNATURE_REQUIRED,
                    SamlStatus.REQUESTER,
                    "a signed SAML logout message is required");
        }
    }

    private static URI requireSloEndpoint(SamlClient client) {
        if (client.sloUrl() == null) {
            throw new SamlResponderException(
                    SamlErrorCodes.CLIENT_MISCONFIGURED,
                    "SAML client " + client.clientId() + " has no single logout service URL");
        }
        return URI.create(client.sloUrl());
    }
}