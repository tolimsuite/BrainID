package cn.tolim.brainid.communal.protocol.saml20.provider;

import cn.tolim.brainid.communal.crypto.keystore.KeyStoreLoader;
import cn.tolim.brainid.communal.data.apps.entity.AppsSAML20Details;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.protocol.saml20.binding.PostBindingAdapter;
import cn.tolim.brainid.communal.protocol.saml20.saml.IDService;
import cn.tolim.brainid.communal.protocol.saml20.saml.TimeService;
import net.shibboleth.shared.resolver.CriteriaSet;
import net.shibboleth.shared.resolver.ResolverException;
import net.shibboleth.shared.xml.SerializeSupport;
import org.apache.commons.lang3.StringUtils;
import org.opensaml.core.criterion.EntityIdCriterion;
import org.opensaml.saml.saml2.core.Assertion;
import org.opensaml.security.credential.Credential;
import org.opensaml.security.credential.UsageType;
import org.opensaml.security.credential.impl.KeyStoreCredentialResolver;
import org.opensaml.security.criteria.UsageCriterion;

import java.util.HashMap;
import java.util.Map;

public final class Saml20AssertionIssuer {

    private static final String DEFAULT_NAME_ID_FORMAT = "unspecified";

    private static final String SIGNATURE_ALGORITHM = "RSAwithSHA256";

    private static final String DIGEST_METHOD = "SHA256";

    private final KeyStoreLoader keyStoreLoader;

    private final String issuerName;

    public Saml20AssertionIssuer(KeyStoreLoader keyStoreLoader, String issuerName) {
        this.keyStoreLoader = keyStoreLoader;
        this.issuerName = issuerName;
    }

    public String issue(Saml20AssertionSpec spec) {
        AppsSAML20Details details = details(spec);
        PostBindingAdapter bindingAdapter = postBindingAdapter();
        Assertion assertion = assertionGenerator().generateAssertion(
                details,
                bindingAdapter,
                spec.recipient(),
                null,
                spec.audience(),
                spec.validitySeconds(),
                new HashMap<>(),
                userInfo(spec.user()));
        return tokenXml(assertion);
    }

    // The token is embedded into the WS-Federation response, where an XML declaration would be misplaced.
    private static String tokenXml(Assertion assertion) {
        String xml = SerializeSupport.nodeToString(assertion.getDOM());
        return xml.startsWith("<?xml")
                ? xml.substring(xml.indexOf("?>") + 2)
                : xml;
    }

    // OpenSAML is bootstrapped after this issuer may already be constructed, so generators are built per issuance.
    private AssertionGenerator assertionGenerator() {
        return new AssertionGenerator(issuerName, new TimeService(), new IDService());
    }

    private PostBindingAdapter postBindingAdapter() {
        PostBindingAdapter bindingAdapter = new PostBindingAdapter();
        bindingAdapter.setSigningCredential(signingCredential());
        return bindingAdapter;
    }

    private Credential signingCredential() {
        String alias = keyStoreLoader.getAlias();
        KeyStoreCredentialResolver credentialResolver = keyStoreLoader.withKeyStore(
                store -> new KeyStoreCredentialResolver(store,
                        Map.of(alias, keyStoreLoader.getKeystorePassword())));
        CriteriaSet criteriaSet = new CriteriaSet();
        criteriaSet.add(new EntityIdCriterion(alias));
        criteriaSet.add(new UsageCriterion(UsageType.SIGNING));
        Credential credential;
        try {
            credential = credentialResolver.resolveSingle(criteriaSet);
        } catch (ResolverException exception) {
            throw new IllegalStateException(
                    "Unable to resolve the SAML signing credential for alias " + alias, exception);
        }
        if (credential == null) {
            throw new IllegalStateException("No SAML signing credential for alias " + alias);
        }
        return credential;
    }

    private static AppsSAML20Details details(Saml20AssertionSpec spec) {
        AppsSAML20Details details = new AppsSAML20Details();
        details.setAudience(spec.audience());
        details.setSpAcsUrl(spec.recipient());
        details.setNameidFormat(StringUtils.isEmpty(spec.user().nameIdFormat())
                ? DEFAULT_NAME_ID_FORMAT : spec.user().nameIdFormat());
        details.setValidityInterval(String.valueOf(spec.validitySeconds()));
        details.setSignature(SIGNATURE_ALGORITHM);
        details.setDigestMethod(DIGEST_METHOD);
        details.setEncrypted("false");
        return details;
    }

    private static UserInfo userInfo(Saml20AssertionSpec.User user) {
        UserInfo userInfo = new UserInfo();
        userInfo.setUsername(user.nameId());
        userInfo.setInstId(user.instId());
        userInfo.setDisplayName(user.displayName());
        userInfo.setEmail(user.email());
        userInfo.setMobile(user.mobile());
        userInfo.setEmployeeNumber(user.employeeNumber());
        userInfo.setDepartment(user.department());
        userInfo.setJobTitle(user.title());
        userInfo.setGivenName(user.givenName());
        userInfo.setFamilyName(user.familyName());
        return userInfo;
    }
}