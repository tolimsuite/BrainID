package cn.tolim.brainid.protocol.saml2.service;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.Optional;

import cn.tolim.brainid.protocol.core.domain.ProtocolSubject;
import cn.tolim.brainid.protocol.saml2.binding.PostBinding;
import cn.tolim.brainid.protocol.saml2.binding.SamlBinding;
import cn.tolim.brainid.protocol.saml2.config.SamlProperties;
import cn.tolim.brainid.protocol.saml2.error.SamlErrorCodes;
import cn.tolim.brainid.protocol.saml2.error.SamlRequestException;
import cn.tolim.brainid.protocol.saml2.error.SamlStatus;
import cn.tolim.brainid.protocol.saml2.request.SamlAuthnRequest;
import cn.tolim.brainid.protocol.saml2.request.SamlAuthnRequestParser;
import cn.tolim.brainid.protocol.saml2.request.SamlAuthnRequestValidator;
import cn.tolim.brainid.protocol.saml2.request.SamlRequestRecord;
import cn.tolim.brainid.protocol.saml2.request.SamlRequestStore;
import cn.tolim.brainid.protocol.saml2.response.SamlHtmlForm;
import cn.tolim.brainid.protocol.saml2.response.SamlResponseBuilder;
import cn.tolim.brainid.protocol.saml2.response.SamlResult;

public final class SamlSsoService {

    private final SamlProperties properties;
    private final SamlAuthnRequestParser parser;
    private final SamlAuthnRequestValidator validator;
    private final SamlClientDirectory directory;
    private final SamlRequestStore requests;
    private final SamlSubjectResolver subjectResolver;
    private final SamlRequestSignatureVerifier signatureVerifier;
    private final SamlResponseBuilder responseBuilder;

    public SamlSsoService(
            SamlProperties properties,
            SamlAuthnRequestParser parser,
            SamlAuthnRequestValidator validator,
            SamlClientDirectory directory,
            SamlRequestStore requests,
            SamlSubjectResolver subjectResolver,
            SamlRequestSignatureVerifier signatureVerifier,
            SamlResponseBuilder responseBuilder) {
        this.properties = Objects.requireNonNull(properties, "properties must not be null");
        this.parser = Objects.requireNonNull(parser, "parser must not be null");
        this.validator = Objects.requireNonNull(validator, "validator must not be null");
        this.directory = Objects.requireNonNull(directory, "directory must not be null");
        this.requests = Objects.requireNonNull(requests, "requests must not be null");
        this.subjectResolver = Objects.requireNonNull(subjectResolver, "subjectResolver must not be null");
        this.signatureVerifier = Objects.requireNonNull(signatureVerifier, "signatureVerifier must not be null");
        this.responseBuilder = Objects.requireNonNull(responseBuilder, "responseBuilder must not be null");
    }

    public SamlResult sso(SamlSsoInput input) {
        if (input.confirmedRequestId() != null && !input.confirmedRequestId().isBlank()) {
            return confirmed(input.confirmedRequestId());
        }
        if (input.samlRequest() == null || input.samlRequest().isBlank()) {
            throw SamlRequestException.invalid("SAMLRequest or "
                    + SamlProperties.CONFIRMED_REQUEST_PARAMETER + " is required");
        }
        SamlAuthnRequest request = parser.parse(input.binding(), input.samlRequest());
        SamlClient client = validator.validate(request);
        requireVerifiedSignature(request, client, input);
        String relayState = RelayStates.requireValid(input.relayState());
        requests.register(request, client, relayState);
        return respond(client, request.id(), relayState, loginReturnUrl(request.id(), input));
    }

    private SamlResult confirmed(String requestId) {
        SamlRequestRecord record = requests.resume(requestId);
        SamlClient client = directory.findByClientId(record.clientId())
                .orElseThrow(() -> new SamlRequestException(
                        SamlErrorCodes.CLIENT_UNKNOWN,
                        SamlStatus.REQUESTER,
                        "unknown SAML client: " + record.clientId()));
        return respond(client, record.id(), record.relayState(), confirmedReturnUrl(record.id()));
    }

    private SamlResult respond(SamlClient client, String requestId, String relayState, String returnUrl) {
        Optional<ProtocolSubject> subject = subjectResolver.currentSubject();
        if (subject.isEmpty()) {
            return new SamlResult.Redirect(loginRedirect(returnUrl));
        }
        requests.consume(requestId);
        String response = responseBuilder.build(client, subject.get(), requestId);
        return new SamlResult.PostForm(SamlHtmlForm.post(
                URI.create(client.acsUrl()),
                PostBinding.encode(response.getBytes(StandardCharsets.UTF_8)),
                relayState));
    }

    private void requireVerifiedSignature(SamlAuthnRequest request, SamlClient client, SamlSsoInput input) {
        if (input.signed()) {
            signatureVerifier.verifyRedirect(client, input.rawQuery(), input.signature(), input.sigAlg());
            return;
        }
        if (request.signed()) {
            signatureVerifier.verifyXml(client, request.document().getDocumentElement());
            return;
        }
        if (properties.requireSignedAuthnRequest() || client.requireSignedRequest()) {
            throw new SamlRequestException(
                    SamlErrorCodes.SIGNATURE_REQUIRED,
                    SamlStatus.REQUESTER,
                    "a signed AuthnRequest is required");
        }
    }

    private String loginReturnUrl(String requestId, SamlSsoInput input) {
        if (input.binding() == SamlBinding.HTTP_REDIRECT && input.rawQuery() != null && !input.rawQuery().isBlank()) {
            return properties.ssoUri() + "?" + input.rawQuery();
        }
        return confirmedReturnUrl(requestId);
    }

    private String confirmedReturnUrl(String requestId) {
        return properties.ssoUri() + "?" + SamlProperties.CONFIRMED_REQUEST_PARAMETER + "=" + urlEncode(requestId);
    }

    private URI loginRedirect(String returnUrl) {
        String loginPage = properties.loginPage().toString();
        String separator = hasQuery(properties.loginPage()) ? "&" : "?";
        return URI.create(loginPage + separator
                + SamlProperties.RETURN_URL_PARAMETER + "=" + urlEncode(returnUrl));
    }

    private static boolean hasQuery(URI uri) {
        String query = uri.getRawQuery();
        return query != null && !query.isEmpty();
    }

    private static String urlEncode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}