package cn.tolim.brainid.protocol.saml2.response;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.function.Function;

import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.protocol.core.domain.ProtocolSubject;
import cn.tolim.brainid.protocol.saml2.binding.SamlXmlNodes;
import cn.tolim.brainid.protocol.saml2.binding.SamlXmlSerializer;
import cn.tolim.brainid.protocol.saml2.config.SamlProperties;
import cn.tolim.brainid.protocol.saml2.error.SamlErrorCodes;
import cn.tolim.brainid.protocol.saml2.error.SamlResponderException;
import cn.tolim.brainid.protocol.saml2.metadata.SamlMetadataService;
import cn.tolim.brainid.protocol.saml2.service.SamlClient;
import cn.tolim.brainid.protocol.saml2.signing.SamlSigner;
import org.opensaml.saml.common.SAMLVersion;
import org.opensaml.saml.saml2.core.Assertion;
import org.opensaml.saml.saml2.core.Attribute;
import org.opensaml.saml.saml2.core.AttributeStatement;
import org.opensaml.saml.saml2.core.AttributeValue;
import org.opensaml.saml.saml2.core.Audience;
import org.opensaml.saml.saml2.core.AudienceRestriction;
import org.opensaml.saml.saml2.core.AuthnContext;
import org.opensaml.saml.saml2.core.AuthnContextClassRef;
import org.opensaml.saml.saml2.core.AuthnStatement;
import org.opensaml.saml.saml2.core.Conditions;
import org.opensaml.saml.saml2.core.NameID;
import org.opensaml.saml.saml2.core.Response;
import org.opensaml.saml.saml2.core.Subject;
import org.opensaml.saml.saml2.core.SubjectConfirmation;
import org.opensaml.saml.saml2.core.SubjectConfirmationData;
import org.w3c.dom.Document;
import org.w3c.dom.Element;

public final class SamlResponseBuilder {

    private static final String AUTHN_CONTEXT_UNSPECIFIED = "urn:oasis:names:tc:SAML:2.0:ac:classes:unspecified";
    private static final String PROTOCOL_ATTRIBUTE_PREFIX = "saml2.";

    private static final Map<String, Function<ProtocolSubject, String>> SUBJECT_FIELDS = Map.of(
            "accountId", ProtocolSubject::subjectId,
            "username", ProtocolSubject::username,
            "displayName", ProtocolSubject::displayName,
            "tenantId", ProtocolSubject::tenantId);

    private static final Map<String, String> DEFAULT_ATTRIBUTES = Map.of(
            "accountId", "accountId",
            "username", "username",
            "displayName", "displayName",
            "tenantId", "tenantId");

    private final SamlProperties properties;
    private final CryptoFacade crypto;
    private final SamlSigner signer;
    private final Clock clock;

    public SamlResponseBuilder(SamlProperties properties, CryptoFacade crypto, SamlSigner signer, Clock clock) {
        this.properties = Objects.requireNonNull(properties, "properties must not be null");
        this.crypto = Objects.requireNonNull(crypto, "crypto must not be null");
        this.signer = Objects.requireNonNull(signer, "signer must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public String build(SamlClient client, ProtocolSubject subject, String inResponseTo) {
        Instant now = clock.instant();
        Instant notOnOrAfter = now.plus(properties.assertionTtl());
        String responseId = SamlObjects.newId(crypto);
        String assertionId = SamlObjects.newId(crypto);

        Response response = SamlObjects.build(Response.DEFAULT_ELEMENT_NAME);
        response.setID(responseId);
        response.setVersion(SAMLVersion.VERSION_20);
        response.setIssueInstant(now);
        response.setDestination(client.acsUrl());
        response.setInResponseTo(inResponseTo);
        response.setIssuer(SamlObjects.issuer(properties.idpEntityId()));
        response.setStatus(SamlObjects.successStatus());
        response.getAssertions().add(assertion(client, subject, now, notOnOrAfter, assertionId, inResponseTo));

        Element responseElement = SamlObjects.marshall(response);
        SamlAssertionValidator.requireValidContract(responseElement, new SamlAssertionValidator.SamlAssertionExpectation(
                client.entityId(),
                client.acsUrl(),
                inResponseTo,
                now,
                properties.clockSkew(),
                properties.assertionTtl()));
        Document document = responseElement.getOwnerDocument();
        Element assertionElement = SamlXmlNodes.findById(document, assertionId)
                .orElseThrow(() -> new IllegalStateException("marshalled assertion is missing: " + assertionId));
        signer.sign(assertionElement, assertionId);
        signer.sign(responseElement, responseId);
        return SamlXmlSerializer.serialize(document);
    }

    private Assertion assertion(
            SamlClient client,
            ProtocolSubject subject,
            Instant now,
            Instant notOnOrAfter,
            String assertionId,
            String inResponseTo) {
        Assertion assertion = SamlObjects.build(Assertion.DEFAULT_ELEMENT_NAME);
        assertion.setID(assertionId);
        assertion.setVersion(SAMLVersion.VERSION_20);
        assertion.setIssueInstant(now);
        assertion.setIssuer(SamlObjects.issuer(properties.idpEntityId()));
        assertion.setSubject(subject(client, subject, notOnOrAfter, inResponseTo));
        assertion.setConditions(conditions(client, now, notOnOrAfter));
        assertion.getAuthnStatements().add(authnStatement(now, SamlObjects.newId(crypto)));
        assertion.getAttributeStatements().add(attributeStatement(client, subject));
        return assertion;
    }

    private static Subject subject(
            SamlClient client, ProtocolSubject subject, Instant notOnOrAfter, String inResponseTo) {
        NameID nameId = SamlObjects.build(NameID.DEFAULT_ELEMENT_NAME);
        nameId.setFormat(SamlMetadataService.PERSISTENT_NAME_ID_FORMAT);
        nameId.setValue(subject.subjectId());

        SubjectConfirmationData confirmationData = SamlObjects.build(SubjectConfirmationData.DEFAULT_ELEMENT_NAME);
        confirmationData.setNotOnOrAfter(notOnOrAfter);
        confirmationData.setRecipient(client.acsUrl());
        confirmationData.setInResponseTo(inResponseTo);

        SubjectConfirmation confirmation = SamlObjects.build(SubjectConfirmation.DEFAULT_ELEMENT_NAME);
        confirmation.setMethod(SubjectConfirmation.METHOD_BEARER);
        confirmation.setSubjectConfirmationData(confirmationData);

        Subject element = SamlObjects.build(Subject.DEFAULT_ELEMENT_NAME);
        element.setNameID(nameId);
        element.getSubjectConfirmations().add(confirmation);
        return element;
    }

    private Conditions conditions(SamlClient client, Instant now, Instant notOnOrAfter) {
        Audience audience = SamlObjects.build(Audience.DEFAULT_ELEMENT_NAME);
        audience.setURI(client.entityId());
        AudienceRestriction audienceRestriction = SamlObjects.build(AudienceRestriction.DEFAULT_ELEMENT_NAME);
        audienceRestriction.getAudiences().add(audience);
        Conditions conditions = SamlObjects.build(Conditions.DEFAULT_ELEMENT_NAME);
        conditions.setNotBefore(now.minus(properties.clockSkew()));
        conditions.setNotOnOrAfter(notOnOrAfter);
        conditions.getAudienceRestrictions().add(audienceRestriction);
        return conditions;
    }

    private static AuthnStatement authnStatement(Instant now, String sessionIndex) {
        AuthnContextClassRef classReference = SamlObjects.build(AuthnContextClassRef.DEFAULT_ELEMENT_NAME);
        classReference.setURI(AUTHN_CONTEXT_UNSPECIFIED);
        AuthnContext authnContext = SamlObjects.build(AuthnContext.DEFAULT_ELEMENT_NAME);
        authnContext.setAuthnContextClassRef(classReference);
        AuthnStatement statement = SamlObjects.build(AuthnStatement.DEFAULT_ELEMENT_NAME);
        statement.setAuthnInstant(now);
        statement.setSessionIndex(sessionIndex);
        statement.setAuthnContext(authnContext);
        return statement;
    }

    private static AttributeStatement attributeStatement(SamlClient client, ProtocolSubject subject) {
        AttributeStatement statement = SamlObjects.build(AttributeStatement.DEFAULT_ELEMENT_NAME);
        for (Map.Entry<String, String> mapping : attributeMapping(client).entrySet()) {
            statement.getAttributes().add(attribute(mapping.getKey(), subject, mapping.getValue(), client.clientId()));
        }
        return statement;
    }

    private static Attribute attribute(String name, ProtocolSubject subject, String field, long clientId) {
        Function<ProtocolSubject, String> reader = SUBJECT_FIELDS.get(field);
        if (reader == null) {
            throw new SamlResponderException(
                    SamlErrorCodes.CLIENT_MISCONFIGURED,
                    "SAML client " + clientId + " maps attribute " + name + " to unknown subject field " + field);
        }
        AttributeValue value = SamlObjects.build(AttributeValue.DEFAULT_ELEMENT_NAME);
        value.setTextContent(reader.apply(subject));
        Attribute attribute = SamlObjects.build(Attribute.DEFAULT_ELEMENT_NAME);
        attribute.setName(name);
        attribute.getAttributeValues().add(value);
        return attribute;
    }

    private static Map<String, String> attributeMapping(SamlClient client) {
        Map<String, String> mapping = new TreeMap<>();
        client.attributes().forEach((name, value) -> {
            if (!name.startsWith(PROTOCOL_ATTRIBUTE_PREFIX)) {
                mapping.put(name, value);
            }
        });
        return mapping.isEmpty() ? new TreeMap<>(DEFAULT_ATTRIBUTES) : mapping;
    }
}