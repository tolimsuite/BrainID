package cn.tolim.brainid.communal.protocol.saml20.provider;

import cn.tolim.brainid.communal.authentication.core.web.AuthorizationUtils;
import cn.tolim.brainid.communal.data.apps.entity.AppsSAML20Details;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.protocol.saml20.binding.BindingAdapter;
import cn.tolim.brainid.communal.protocol.saml20.saml.IDService;
import cn.tolim.brainid.communal.protocol.saml20.saml.SignatureAlgorithmPolicy;
import cn.tolim.brainid.communal.protocol.saml20.saml.TimeService;
import cn.tolim.brainid.communal.protocol.saml20.saml.XmlSigningSupport;
import cn.tolim.brainid.communal.protocol.saml20.xml.IssuerGenerator;
import org.opensaml.saml.saml2.core.Assertion;
import org.opensaml.saml.saml2.core.AttributeStatement;
import org.opensaml.saml.saml2.core.AuthnStatement;
import org.opensaml.saml.saml2.core.Conditions;
import org.opensaml.saml.saml2.core.Issuer;
import org.opensaml.saml.saml2.core.Subject;
import org.opensaml.saml.saml2.core.impl.AssertionBuilder;
import org.opensaml.security.SecurityException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;

public class AssertionGenerator {
    private static final Logger logger = LoggerFactory.getLogger(AssertionGenerator.class);

    private final IssuerGenerator issuerGenerator;
    private final SubjectGenerator subjectGenerator;
    private final IDService idService;
    private final TimeService timeService;
    private final AuthnStatementGenerator authnStatementGenerator;
    private final AttributeStatementGenerator attributeStatementGenerator;
    private final ConditionsGenerator conditionsGenerator;

    public AssertionGenerator(
            String issuerName,
            TimeService timeService,
            IDService idService) {
        this.timeService = timeService;
        this.idService = idService;
        issuerGenerator = new IssuerGenerator(issuerName);
        subjectGenerator = new SubjectGenerator(timeService);
        authnStatementGenerator = new AuthnStatementGenerator();
        attributeStatementGenerator = new AttributeStatementGenerator();
        conditionsGenerator = new ConditionsGenerator();
    }

    public Assertion generateAssertion(
            AppsSAML20Details saml20Details,
            BindingAdapter bindingAdapter,
            String assertionConsumerURL,
            String inResponseTo,
            String audienceUrl,
            int validInSeconds,
            HashMap<String, String> attributeMap,
            UserInfo userInfo
    ) {

        Assertion assertion = new AssertionBuilder().buildObject();
        Subject subject = subjectGenerator.generateSubject(
                saml20Details,
                assertionConsumerURL,
                inResponseTo,
                validInSeconds,
                userInfo);
        assertion.setSubject(subject);
        Issuer issuer = issuerGenerator.generateIssuer();
        assertion.setIssuer(issuer);
        Instant authnInstant = Instant.ofEpochMilli(WebContext.getSession().getCreationTime());
        AuthnStatement authnStatement = authnStatementGenerator.generateAuthnStatement(authnInstant);
        assertion.getAuthnStatements().add(authnStatement);
        ArrayList<GrantedAuthority> grantedAuthoritys = new ArrayList<GrantedAuthority>();
        grantedAuthoritys.add(new SimpleGrantedAuthority("ROLE_USER"));
        for (GrantedAuthority anthGrantedAuthority : ((UsernamePasswordAuthenticationToken) AuthorizationUtils.getAuthentication()).getAuthorities()) {
            grantedAuthoritys.add(anthGrantedAuthority);
        }
        AttributeStatement attributeStatement =
                attributeStatementGenerator.generateAttributeStatement(
                        saml20Details,
                        grantedAuthoritys,
                        attributeMap,
                        userInfo);
        assertion.getAttributeStatements().add(attributeStatement);
        assertion.setID(idService.generateID());
        assertion.setIssueInstant(timeService.getCurrentDateTime());
        Conditions conditions = conditionsGenerator.generateConditions(audienceUrl, validInSeconds);
        assertion.setConditions(conditions);
        try {
            if (bindingAdapter.getSigningCredential() == null) {
                throw new SecurityException("Signing Credential is null...");
            }
            logger.debug("EntityId " + bindingAdapter.getSigningCredential().getEntityId());
            String signatureAlgorithm = SignatureAlgorithmPolicy.signatureAlgorithmUri(
                    saml20Details.getSignature());
            String digestAlgorithm = SignatureAlgorithmPolicy.digestAlgorithmUri(
                    saml20Details.getDigestMethod());
            XmlSigningSupport.sign(assertion, bindingAdapter.getSigningCredential(),
                    signatureAlgorithm, digestAlgorithm);
            logger.debug("assertion.isSigned " + assertion.isSigned());
        } catch (SecurityException e) {
            logger.error("Unable to sign SAML assertion", e);
            throw new IllegalStateException("Unable to sign SAML assertion", e);
        }

        return assertion;
    }
}