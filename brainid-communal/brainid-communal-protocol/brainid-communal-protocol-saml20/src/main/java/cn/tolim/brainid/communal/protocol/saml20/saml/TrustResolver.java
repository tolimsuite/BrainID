package cn.tolim.brainid.communal.protocol.saml20.saml;

import cn.tolim.brainid.communal.crypto.keystore.KeyStoreLoader;
import cn.tolim.brainid.communal.crypto.keystore.KeyStoreUtil;
import org.opensaml.saml.common.binding.security.impl.MessageLifetimeSecurityHandler;
import org.opensaml.saml.common.binding.security.impl.MessageReplaySecurityHandler;
import org.opensaml.saml.security.impl.SAMLSignatureProfileValidator;
import org.opensaml.security.credential.impl.KeyStoreCredentialResolver;

import java.util.Map;

public class TrustResolver {

    KeyStoreCredentialResolver keyStoreCredentialResolver;
    SignatureSecurityPolicyRule signatureSecurityPolicyRule;
    RedirectSignatureSecurityPolicyRule redirectSignatureSecurityPolicyRule;
    SecurityPolicyDelegate staticSecurityPolicyResolver;
    String binding;

    public TrustResolver() {
        super();
    }

    public TrustResolver(KeyStoreLoader keyStoreLoader, String issuing, String password,
                         MessageLifetimeSecurityHandler issueInstantHandler,
                         MessageReplaySecurityHandler replayHandler,
                         String binding) {
        super();
        this.binding = binding;
        buildKeyStoreCredentialResolver(keyStoreLoader, issuing, password);
        initPolicyRule();
        loadStaticSecurityPolicyResolver(issueInstantHandler, replayHandler);
    }

    public TrustResolver(byte[] trustKeyStore, String keyStoreType, String storePassword,
                         String issuing, String password, MessageLifetimeSecurityHandler issueInstantHandler,
                         MessageReplaySecurityHandler replayHandler, String binding) {
        super();
        this.binding = binding;
        buildKeyStoreCredentialResolver(trustKeyStore, keyStoreType, storePassword, issuing, password);
        initPolicyRule();
        loadStaticSecurityPolicyResolver(issueInstantHandler, replayHandler);
    }

    public TrustResolver(byte[] trustKeyStore, String keyStoreType, String storePassword,
                         String issuing, MessageLifetimeSecurityHandler issueInstantHandler,
                         MessageReplaySecurityHandler replayHandler, String binding) {
        super();
        this.binding = binding;
        // Trusted certificate entries reject a password, so the resolver must use a null entry password.
        keyStoreCredentialResolver = KeyStoreUtil.withKeyStore(
                trustKeyStore, keyStoreType, storePassword,
                store -> new KeyStoreCredentialResolver(store, Map.of()));
        initPolicyRule();
        loadStaticSecurityPolicyResolver(issueInstantHandler, replayHandler);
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
        redirectSignatureSecurityPolicyRule = new RedirectSignatureSecurityPolicyRule(
                signatureSecurityPolicyRule.getTrustEngine());
    }

    public void loadStaticSecurityPolicyResolver(
            MessageLifetimeSecurityHandler issueInstantHandler,
            MessageReplaySecurityHandler replayHandler) {
        SecurityPolicyDelegate securityPolicyDelegate = new SecurityPolicyDelegate();
        if ("post".equalsIgnoreCase(binding)) {
            securityPolicyDelegate.addSecurityPolicy(signatureSecurityPolicyRule);
        } else if ("redirect".equalsIgnoreCase(binding)) {
            securityPolicyDelegate.addSecurityPolicy(redirectSignatureSecurityPolicyRule);
        } else {
            throw new IllegalArgumentException("Unsupported SAML binding: " + binding);
        }
        securityPolicyDelegate.addSecurityPolicy(issueInstantHandler);
        securityPolicyDelegate.addSecurityPolicy(replayHandler);
        staticSecurityPolicyResolver = securityPolicyDelegate;
    }

    public KeyStoreCredentialResolver getKeyStoreCredentialResolver() {
        return keyStoreCredentialResolver;
    }

    public SecurityPolicyDelegate getStaticSecurityPolicyResolver() {
        return staticSecurityPolicyResolver;
    }
}