package cn.tolim.brainid.communal.protocol.saml20.saml;

import cn.tolim.brainid.communal.crypto.keystore.KeyStoreLoader;
import cn.tolim.brainid.communal.crypto.keystore.KeyStoreUtil;
import org.opensaml.common.binding.security.IssueInstantRule;
import org.opensaml.common.binding.security.MessageReplayRule;
import org.opensaml.security.SAMLSignatureProfileValidator;
import org.opensaml.ws.security.provider.StaticSecurityPolicyResolver;
import org.opensaml.xml.security.credential.KeyStoreCredentialResolver;

import java.util.Map;

public class TrustResolver {

    KeyStoreCredentialResolver keyStoreCredentialResolver;
    SignatureSecurityPolicyRule signatureSecurityPolicyRule;
    RedirectSignatureSecurityPolicyRule redirectSignatureSecurityPolicyRule;
    StaticSecurityPolicyResolver staticSecurityPolicyResolver;
    String binding;

    public TrustResolver() {
        super();
    }

    public TrustResolver(KeyStoreLoader keyStoreLoader, String issuing, String password,
                         IssueInstantRule issueInstantRule, MessageReplayRule messageReplayRule,
                         String binding) {
        super();
        this.binding = binding;
        buildKeyStoreCredentialResolver(keyStoreLoader, issuing, password);
        initPolicyRule();
        loadStaticSecurityPolicyResolver(issueInstantRule, messageReplayRule);
    }

    public TrustResolver(byte[] trustKeyStore, String keyStoreType, String storePassword,
                         String issuing, String password, IssueInstantRule issueInstantRule,
                         MessageReplayRule messageReplayRule, String binding) {
        super();
        this.binding = binding;
        buildKeyStoreCredentialResolver(trustKeyStore, keyStoreType, storePassword, issuing, password);
        initPolicyRule();
        loadStaticSecurityPolicyResolver(issueInstantRule, messageReplayRule);
    }

    public TrustResolver(byte[] trustKeyStore, String keyStoreType, String storePassword,
                         String issuing, IssueInstantRule issueInstantRule,
                         MessageReplayRule messageReplayRule, String binding) {
        super();
        this.binding = binding;
        // Trusted certificate entries reject a password, so the resolver must use a null entry password.
        keyStoreCredentialResolver = KeyStoreUtil.withKeyStore(
                trustKeyStore, keyStoreType, storePassword,
                store -> new KeyStoreCredentialResolver(store, Map.of()));
        initPolicyRule();
        loadStaticSecurityPolicyResolver(issueInstantRule, messageReplayRule);
    }

    public KeyStoreCredentialResolver buildKeyStoreCredentialResolver(
            KeyStoreLoader keyStoreLoader, String key, String password) {
        Map<String, String> passwords = Map.of(key, password);
        keyStoreCredentialResolver = keyStoreLoader.withKeyStore(
                store -> new KeyStoreCredentialResolver(store, passwords));
        return keyStoreCredentialResolver;
    }

    public KeyStoreCredentialResolver buildKeyStoreCredentialResolver(
            byte[] trustKeyStore, String keyStoreType, String storePassword,
            String key, String password) {
        Map<String, String> passwords = Map.of(key, password);
        keyStoreCredentialResolver = KeyStoreUtil.withKeyStore(
                trustKeyStore, keyStoreType, storePassword,
                store -> new KeyStoreCredentialResolver(store, passwords));
        return keyStoreCredentialResolver;
    }

    public void initPolicyRule() {
        signatureSecurityPolicyRule = new SignatureSecurityPolicyRule(
                keyStoreCredentialResolver, new SAMLSignatureProfileValidator());
        signatureSecurityPolicyRule.loadTrustEngine();
        redirectSignatureSecurityPolicyRule = new RedirectSignatureSecurityPolicyRule(
                signatureSecurityPolicyRule.getTrustEngine());
    }

    public void loadStaticSecurityPolicyResolver(
            IssueInstantRule issueInstantRule,
            MessageReplayRule messageReplayRule) {
        SecurityPolicyDelegate securityPolicyDelegate = new SecurityPolicyDelegate();
        if ("post".equalsIgnoreCase(binding)) {
            securityPolicyDelegate.addSecurityPolicy(signatureSecurityPolicyRule);
        } else if ("redirect".equalsIgnoreCase(binding)) {
            securityPolicyDelegate.addSecurityPolicy(redirectSignatureSecurityPolicyRule);
        } else {
            throw new IllegalArgumentException("Unsupported SAML binding: " + binding);
        }
        securityPolicyDelegate.addSecurityPolicy(issueInstantRule);
        securityPolicyDelegate.addSecurityPolicy(messageReplayRule);
        staticSecurityPolicyResolver = new StaticSecurityPolicyResolver(securityPolicyDelegate);
    }

    public KeyStoreCredentialResolver getKeyStoreCredentialResolver() {
        return keyStoreCredentialResolver;
    }

    public StaticSecurityPolicyResolver getStaticSecurityPolicyResolver() {
        return staticSecurityPolicyResolver;
    }
}
