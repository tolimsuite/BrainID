package cn.tolim.brainid.protocol.saml2.request;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.Set;

import cn.tolim.brainid.protocol.saml2.binding.SamlBinding;
import cn.tolim.brainid.protocol.saml2.config.SamlProperties;
import cn.tolim.brainid.protocol.saml2.error.SamlErrorCodes;
import cn.tolim.brainid.protocol.saml2.error.SamlRequestException;
import cn.tolim.brainid.protocol.saml2.error.SamlStatus;
import cn.tolim.brainid.protocol.saml2.metadata.SamlMetadataService;
import cn.tolim.brainid.protocol.saml2.service.SamlClient;
import cn.tolim.brainid.protocol.saml2.service.SamlClientDirectory;

public final class SamlAuthnRequestValidator {

    private static final String UNSPECIFIED_NAME_ID_FORMAT = "urn:oasis:names:tc:SAML:2.0:nameid-format:unspecified";

    private static final Set<String> SUPPORTED_NAME_ID_FORMATS = Set.of(
            SamlMetadataService.PERSISTENT_NAME_ID_FORMAT, UNSPECIFIED_NAME_ID_FORMAT);

    private final SamlClientDirectory directory;
    private final SamlProperties properties;
    private final Clock clock;

    public SamlAuthnRequestValidator(SamlClientDirectory directory, SamlProperties properties, Clock clock) {
        this.directory = Objects.requireNonNull(directory, "directory must not be null");
        this.properties = Objects.requireNonNull(properties, "properties must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public SamlClient validate(SamlAuthnRequest request) {
        SamlClient client = directory.findByEntityId(request.issuer())
                .orElseThrow(() -> new SamlRequestException(
                        SamlErrorCodes.CLIENT_UNKNOWN,
                        SamlStatus.REQUESTER,
                        "unknown SAML service provider: " + request.issuer()));
        requireDestination(request);
        requireAssertionConsumerService(request, client);
        requireProtocolBinding(request);
        requireNameIdFormat(request);
        requireIssueInstant(request);
        requireInteractiveFlow(request);
        return client;
    }

    // A request may only target the ACS URL registered for the issuing service provider.
    private static void requireAssertionConsumerService(SamlAuthnRequest request, SamlClient client) {
        if (request.assertionConsumerServiceUrl() == null
                || request.assertionConsumerServiceUrl().equals(client.acsUrl())) {
            return;
        }
        throw new SamlRequestException(
                SamlErrorCodes.REQUEST_ACS_MISMATCH,
                SamlStatus.REQUESTER,
                "AuthnRequest AssertionConsumerServiceURL is not registered for the service provider");
    }

    private void requireDestination(SamlAuthnRequest request) {
        if (request.destination() == null) {
            return;
        }
        String expected = properties.ssoUri().toString();
        if (!expected.equals(request.destination())) {
            throw SamlRequestException.invalid(
                    "AuthnRequest Destination does not match the IdP SSO endpoint " + expected);
        }
    }

    private static void requireProtocolBinding(SamlAuthnRequest request) {
        if (request.protocolBinding() == null) {
            return;
        }
        SamlBinding requested = SamlBinding.fromUri(request.protocolBinding())
                .orElseThrow(() -> new SamlRequestException(
                        SamlErrorCodes.FLOW_UNSUPPORTED,
                        SamlStatus.UNSUPPORTED_BINDING,
                        "unsupported AuthnRequest ProtocolBinding: " + request.protocolBinding()));
        if (requested != SamlBinding.HTTP_POST) {
            throw new SamlRequestException(
                    SamlErrorCodes.FLOW_UNSUPPORTED,
                    SamlStatus.UNSUPPORTED_BINDING,
                    "the IdP returns assertions with the HTTP-POST binding only");
        }
    }

    private static void requireNameIdFormat(SamlAuthnRequest request) {
        if (request.nameIdFormat() == null || SUPPORTED_NAME_ID_FORMATS.contains(request.nameIdFormat())) {
            return;
        }
        throw new SamlRequestException(
                SamlErrorCodes.FLOW_UNSUPPORTED,
                SamlStatus.INVALID_NAME_ID_POLICY,
                "unsupported NameIDPolicy format: " + request.nameIdFormat());
    }

    private void requireIssueInstant(SamlAuthnRequest request) {
        Instant now = clock.instant();
        if (request.issueInstant().isAfter(now.plus(properties.clockSkew()))) {
            throw SamlRequestException.invalid("AuthnRequest IssueInstant is in the future");
        }
        if (request.issueInstant().isBefore(now.minus(properties.requestTtl()))) {
            throw new SamlRequestException(
                    SamlErrorCodes.REQUEST_EXPIRED, SamlStatus.REQUESTER, "AuthnRequest has expired");
        }
    }

    private static void requireInteractiveFlow(SamlAuthnRequest request) {
        if (request.passive()) {
            throw new SamlRequestException(
                    SamlErrorCodes.FLOW_UNSUPPORTED,
                    SamlStatus.NO_PASSIVE,
                    "passive authentication is not supported");
        }
        if (request.forceAuthn()) {
            throw new SamlRequestException(
                    SamlErrorCodes.FLOW_UNSUPPORTED,
                    SamlStatus.REQUEST_DENIED,
                    "forced re-authentication is not supported");
        }
    }
}