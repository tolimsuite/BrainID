package cn.tolim.brainid.communal.protocol.saml20.consumer;

import cn.tolim.brainid.communal.protocol.saml20.saml.IDService;
import cn.tolim.brainid.communal.protocol.saml20.saml.TimeService;
import cn.tolim.brainid.communal.protocol.saml20.xml.IssuerGenerator;
import org.opensaml.saml.saml2.core.AuthnRequest;
import org.opensaml.saml.saml2.core.impl.AuthnRequestBuilder;

public class AuthnRequestGenerator {

    private final String issuingEntityName;
    private final TimeService timeService;
    private final IDService idService;
    private IssuerGenerator issuerGenerator;

    public AuthnRequestGenerator(String issuingEntityName, TimeService timeService, IDService idService) {
        super();
        this.issuingEntityName = issuingEntityName;
        this.timeService = timeService;
        this.idService = idService;

        issuerGenerator = new IssuerGenerator(this.issuingEntityName);
    }

    public AuthnRequest generateAuthnRequest(String destination, String responseLocation) {
        AuthnRequest authnRequest = new AuthnRequestBuilder().buildObject();

        authnRequest.setAssertionConsumerServiceURL(responseLocation);
        authnRequest.setID(idService.generateID());
        authnRequest.setIssueInstant(timeService.getCurrentDateTime());
        authnRequest.setDestination(destination);

        authnRequest.setIssuer(issuerGenerator.generateIssuer());

        return authnRequest;
    }

}