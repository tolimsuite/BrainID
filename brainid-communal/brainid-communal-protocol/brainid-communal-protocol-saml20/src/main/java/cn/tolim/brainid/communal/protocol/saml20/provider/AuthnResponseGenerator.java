package cn.tolim.brainid.communal.protocol.saml20.provider;

import cn.tolim.brainid.communal.core.constant.web.ConstsBoolean;
import cn.tolim.brainid.communal.data.action.ActionContext;
import cn.tolim.brainid.communal.data.action.ActionService;
import cn.tolim.brainid.communal.data.apps.entity.AppsSAML20Details;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.protocol.saml20.binding.BindingAdapter;
import cn.tolim.brainid.communal.protocol.saml20.saml.AuthnRequestInfo;
import cn.tolim.brainid.communal.protocol.saml20.saml.IDService;
import cn.tolim.brainid.communal.protocol.saml20.saml.TimeService;
import cn.tolim.brainid.communal.protocol.saml20.xml.IssuerGenerator;
import org.opensaml.Configuration;
import org.opensaml.common.SAMLVersion;
import org.opensaml.saml2.core.Assertion;
import org.opensaml.saml2.core.EncryptedAssertion;
import org.opensaml.saml2.core.Response;
import org.opensaml.saml2.core.StatusCode;
import org.opensaml.saml2.core.impl.ResponseBuilder;
import org.opensaml.saml2.encryption.Encrypter;
import org.opensaml.saml2.encryption.Encrypter.KeyPlacement;
import org.opensaml.xml.encryption.EncryptionConstants;
import org.opensaml.xml.encryption.EncryptionParameters;
import org.opensaml.xml.encryption.KeyEncryptionParameters;
import org.opensaml.xml.security.keyinfo.KeyInfoGeneratorFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

public class AuthnResponseGenerator {
    private static final Logger logger = LoggerFactory.getLogger(AuthnResponseGenerator.class);
    private String issuerName;
    private IDService idService;
    private TimeService timeService;
    private AssertionGenerator assertionGenerator;
    private IssuerGenerator issuerGenerator;
    private StatusGenerator statusGenerator;
    private ActionService actionService;

    public AuthnResponseGenerator(String issuerName, TimeService timeService, IDService idService,
                                  ActionService actionService) {
        this.issuerName = issuerName;
        this.idService = idService;
        this.timeService = timeService;
        this.actionService = actionService;
        issuerGenerator = new IssuerGenerator(this.issuerName);
        assertionGenerator = new AssertionGenerator(issuerName, timeService, idService);
        statusGenerator = new StatusGenerator();
    }

    public Response generateAuthnResponse(AppsSAML20Details saml20Details,
                                          AuthnRequestInfo authnRequestInfo,
                                          HashMap<String, String> attributeMap,
                                          BindingAdapter bindingAdapter,
                                          UserInfo currentUser) {

        Response authResponse = new ResponseBuilder().buildObject();
        attributeMap.putAll(actionClaims(saml20Details, currentUser, attributeMap));
        Assertion assertion = assertionGenerator.generateAssertion(
                saml20Details,
                bindingAdapter,
                saml20Details.getSpAcsUrl(),
                authnRequestInfo.getAuthnRequestID(),
                saml20Details.getAudience(),
                Integer.parseInt(saml20Details.getValidityInterval()),
                attributeMap,
                currentUser);

        if (ConstsBoolean.isTrue(saml20Details.getEncrypted())) {
            logger.info("begin to encrypt assertion");
            try {
                EncryptionParameters encryptionParameters = new EncryptionParameters();
                encryptionParameters.setAlgorithm(EncryptionConstants.ALGO_ID_BLOCKCIPHER_AES128);
                logger.info("encryption assertion Algorithm : " + EncryptionConstants.ALGO_ID_BLOCKCIPHER_AES128);
                KeyEncryptionParameters keyEncryptionParameters = new KeyEncryptionParameters();
                keyEncryptionParameters.setEncryptionCredential(bindingAdapter.getSpSigningCredential());
                keyEncryptionParameters.setAlgorithm(EncryptionConstants.ALGO_ID_KEYTRANSPORT_RSA15);
                logger.info("keyEncryption  Algorithm : " + EncryptionConstants.ALGO_ID_KEYTRANSPORT_RSA15);
                KeyInfoGeneratorFactory keyInfoGeneratorFactory = Configuration
                        .getGlobalSecurityConfiguration()
                        .getKeyInfoGeneratorManager().getDefaultManager()
                        .getFactory(bindingAdapter.getSpSigningCredential());
                keyEncryptionParameters.setKeyInfoGenerator(keyInfoGeneratorFactory.newInstance());
                Encrypter encrypter = new Encrypter(encryptionParameters, keyEncryptionParameters);
                encrypter.setKeyPlacement(KeyPlacement.PEER);
                EncryptedAssertion encryptedAssertion = encrypter.encrypt(assertion);
                authResponse.getEncryptedAssertions().add(encryptedAssertion);
            } catch (Exception e) {
                logger.info("Unable to encrypt assertion .", e);
            }
        } else {
            authResponse.getAssertions().add(assertion);
        }

        authResponse.setIssuer(issuerGenerator.generateIssuer());
        authResponse.setID(idService.generateID());
        authResponse.setVersion(SAMLVersion.VERSION_20);
        authResponse.setIssueInstant(timeService.getCurrentDateTime());
        authResponse.setInResponseTo(authnRequestInfo.getAuthnRequestID());
        authResponse.setDestination(saml20Details.getSpAcsUrl());
        authResponse.setStatus(statusGenerator.generateStatus(StatusCode.SUCCESS_URI));

        logger.debug("authResponse.getStatus().getElementQName().getNamespaceURI {}", authResponse.getStatus().getElementQName().getNamespaceURI());
        logger.debug("authResponse.isSigned {}", authResponse.isSigned());
        return authResponse;
    }

    // Standard SAML user attributes replace mapped values that reuse the same attribute name.
    private Map<String, String> actionClaims(AppsSAML20Details saml20Details, UserInfo currentUser,
                                             HashMap<String, String> attributeMap) {
        ActionContext context = new ActionContext(
                ActionContext.userAttributes(currentUser),
                ActionContext.applicationAttributes(saml20Details.getId(),
                        saml20Details.getAppName(), saml20Details.getProtocol(),
                        saml20Details.getOrgId()),
                ActionContext.sessionAttributes(saml20Details.getInstId(), null, null),
                new LinkedHashMap<>(attributeMap));
        return actionService.claimValues(saml20Details.getInstId(), saml20Details.getId(),
                context);
    }

}
