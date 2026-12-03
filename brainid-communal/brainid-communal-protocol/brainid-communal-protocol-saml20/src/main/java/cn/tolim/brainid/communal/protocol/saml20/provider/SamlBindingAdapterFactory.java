package cn.tolim.brainid.communal.protocol.saml20.provider;

import cn.tolim.brainid.communal.crypto.keystore.KeyStoreLoader;
import cn.tolim.brainid.communal.protocol.saml20.binding.PostBindingAdapter;
import cn.tolim.brainid.communal.protocol.saml20.extract.ExtractPostBindingAdapter;
import cn.tolim.brainid.communal.protocol.saml20.extract.ExtractRedirectBindingAdapter;
import cn.tolim.brainid.communal.protocol.saml20.extract.OpenHTTPPostDecoder;
import cn.tolim.brainid.communal.protocol.saml20.extract.OpenHTTPRedirectDecoder;
import org.opensaml.common.binding.security.IssueInstantRule;
import org.opensaml.common.binding.security.MessageReplayRule;

public final class SamlBindingAdapterFactory {

    private final OpenHTTPPostDecoder postDecoder;
    private final OpenHTTPRedirectDecoder redirectDecoder;
    private final KeyStoreLoader keyStoreLoader;
    private final IssueInstantRule issueInstantRule;
    private final MessageReplayRule messageReplayRule;
    private final String issuerEntityName;

    public SamlBindingAdapterFactory(OpenHTTPPostDecoder postDecoder,
                                     OpenHTTPRedirectDecoder redirectDecoder,
                                     KeyStoreLoader keyStoreLoader,
                                     IssueInstantRule issueInstantRule,
                                     MessageReplayRule messageReplayRule,
                                     String issuerEntityName) {
        this.postDecoder = postDecoder;
        this.redirectDecoder = redirectDecoder;
        this.keyStoreLoader = keyStoreLoader;
        this.issueInstantRule = issueInstantRule;
        this.messageReplayRule = messageReplayRule;
        this.issuerEntityName = issuerEntityName;
    }

    public ExtractPostBindingAdapter postExtractor() {
        ExtractPostBindingAdapter adapter = new ExtractPostBindingAdapter(postDecoder);
        adapter.setIssueInstantRule(issueInstantRule);
        adapter.setMessageReplayRule(messageReplayRule);
        adapter.setKeyStoreLoader(keyStoreLoader);
        return adapter;
    }

    public ExtractRedirectBindingAdapter redirectExtractor() {
        ExtractRedirectBindingAdapter adapter = new ExtractRedirectBindingAdapter(redirectDecoder);
        adapter.setIssueInstantRule(issueInstantRule);
        adapter.setMessageReplayRule(messageReplayRule);
        adapter.setKeyStoreLoader(keyStoreLoader);
        return adapter;
    }

    public PostBindingAdapter postBindingAdapter() {
        PostBindingAdapter adapter = new PostBindingAdapter();
        adapter.setIssuerEntityName(issuerEntityName);
        return adapter;
    }
}
