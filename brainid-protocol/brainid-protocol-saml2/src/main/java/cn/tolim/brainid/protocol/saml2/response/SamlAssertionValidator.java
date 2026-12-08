package cn.tolim.brainid.protocol.saml2.response;

import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Objects;

import cn.tolim.brainid.protocol.saml2.binding.SamlXmlNodes;
import cn.tolim.brainid.protocol.saml2.error.SamlErrorCodes;
import cn.tolim.brainid.protocol.saml2.error.SamlResponderException;
import org.opensaml.saml.saml2.core.SubjectConfirmation;
import org.w3c.dom.Element;

// Checks a built Response before delivery against the assertion contract a service provider will enforce.
public final class SamlAssertionValidator {

    private static final String ASSERTION_NAMESPACE = "urn:oasis:names:tc:SAML:2.0:assertion";

    public static void requireValidContract(Element response, SamlAssertionExpectation expectation) {
        requireAttribute(response, "InResponseTo", expectation.inResponseTo(), "Response");
        requireAttribute(response, "Destination", expectation.recipient(), "Response");
        Element assertion = singleAssertion(response);
        requireSubject(assertion, expectation);
        requireConditions(assertion, expectation);
        if (SamlXmlNodes.children(assertion, ASSERTION_NAMESPACE, "AuthnStatement").isEmpty()) {
            throw invalid("the assertion has no AuthnStatement");
        }
    }

    private static Element singleAssertion(Element response) {
        List<Element> assertions = SamlXmlNodes.children(response, ASSERTION_NAMESPACE, "Assertion");
        if (assertions.size() != 1) {
            throw invalid("the response must carry exactly one assertion but carried " + assertions.size());
        }
        return assertions.getFirst();
    }

    private static void requireSubject(Element assertion, SamlAssertionExpectation expectation) {
        Element subject = child(assertion, "Subject");
        Element nameId = child(subject, "NameID");
        if (nameId.getTextContent() == null || nameId.getTextContent().isBlank()) {
            throw invalid("the assertion subject has no NameID");
        }
        Element confirmation = SamlXmlNodes.children(subject, ASSERTION_NAMESPACE, "SubjectConfirmation").stream()
                .filter(candidate -> SubjectConfirmation.METHOD_BEARER.equals(candidate.getAttribute("Method")))
                .filter(candidate -> SamlXmlNodes.firstChild(
                        candidate, ASSERTION_NAMESPACE, "SubjectConfirmationData").isPresent())
                .findFirst()
                .orElseThrow(() -> invalid("the assertion has no bearer subject confirmation"));
        Element data = child(confirmation, "SubjectConfirmationData");
        requireAttribute(data, "Recipient", expectation.recipient(), "SubjectConfirmationData");
        requireAttribute(data, "InResponseTo", expectation.inResponseTo(), "SubjectConfirmationData");
        Instant notOnOrAfter = requireInstant(data, "NotOnOrAfter", "SubjectConfirmationData");
        if (!notOnOrAfter.isAfter(expectation.now())) {
            throw invalid("the subject confirmation has already expired");
        }
        if (notOnOrAfter.isAfter(expectation.latestAcceptableExpiry())) {
            throw invalid("the subject confirmation outlives the assertion time to live");
        }
    }

    private static void requireConditions(Element assertion, SamlAssertionExpectation expectation) {
        Element conditions = child(assertion, "Conditions");
        Instant notBefore = requireInstant(conditions, "NotBefore", "Conditions");
        Instant notOnOrAfter = requireInstant(conditions, "NotOnOrAfter", "Conditions");
        if (notBefore.isAfter(expectation.now().plus(expectation.clockSkew()))) {
            throw invalid("the assertion conditions start after the current time beyond the clock skew");
        }
        if (!notOnOrAfter.isAfter(expectation.now())) {
            throw invalid("the assertion conditions have already expired");
        }
        if (notOnOrAfter.isAfter(expectation.latestAcceptableExpiry())) {
            throw invalid("the assertion conditions outlive the assertion time to live");
        }
        boolean audienceMatches = SamlXmlNodes.children(conditions, ASSERTION_NAMESPACE, "AudienceRestriction").stream()
                .flatMap(restriction -> SamlXmlNodes.children(
                        restriction, ASSERTION_NAMESPACE, "Audience").stream())
                .map(Element::getTextContent)
                .filter(Objects::nonNull)
                .map(String::strip)
                .anyMatch(expectation.audience()::equals);
        if (!audienceMatches) {
            throw invalid("the assertion audience does not contain " + expectation.audience());
        }
    }

    private static void requireAttribute(Element parent, String name, String expected, String element) {
        String actual = parent.getAttribute(name).strip();
        if (!expected.equals(actual)) {
            throw invalid(element + " " + name + " is " + actual + " instead of " + expected);
        }
    }

    private static Instant requireInstant(Element parent, String name, String element) {
        String value = parent.getAttribute(name);
        if (value.isBlank()) {
            throw invalid(element + " has no " + name);
        }
        try {
            return Instant.parse(value.strip());
        } catch (DateTimeParseException e) {
            throw invalid(element + " " + name + " is not an xs:dateTime: " + value);
        }
    }

    private static Element child(Element parent, String localName) {
        return SamlXmlNodes.firstChild(parent, ASSERTION_NAMESPACE, localName)
                .orElseThrow(() -> invalid("the assertion has no " + localName));
    }

    private static SamlResponderException invalid(String message) {
        return new SamlResponderException(SamlErrorCodes.RESPONSE_INVALID, "invalid SAML response: " + message);
    }

    private SamlAssertionValidator() {
    }

    public record SamlAssertionExpectation(
            String audience,
            String recipient,
            String inResponseTo,
            Instant now,
            Duration clockSkew,
            Duration maxLifetime) {

        public SamlAssertionExpectation {
            if (audience == null || audience.isBlank()) {
                throw new IllegalArgumentException("audience must not be blank");
            }
            if (recipient == null || recipient.isBlank()) {
                throw new IllegalArgumentException("recipient must not be blank");
            }
            if (inResponseTo == null || inResponseTo.isBlank()) {
                throw new IllegalArgumentException("inResponseTo must not be blank");
            }
            Objects.requireNonNull(now, "now must not be null");
            Objects.requireNonNull(clockSkew, "clockSkew must not be null");
            Objects.requireNonNull(maxLifetime, "maxLifetime must not be null");
        }

        Instant latestAcceptableExpiry() {
            return now.plus(maxLifetime).plus(clockSkew);
        }
    }
}