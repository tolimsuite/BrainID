package cn.tolim.brainid.communal.protocol.saml20.provider;

import cn.tolim.brainid.communal.crypto.keystore.KeyStoreLoader;
import cn.tolim.brainid.communal.protocol.saml20.binding.PostBindingAdapter;
import cn.tolim.brainid.communal.protocol.saml20.extract.ExtractPostBindingAdapter;
import cn.tolim.brainid.communal.protocol.saml20.extract.ExtractRedirectBindingAdapter;
import net.shibboleth.shared.xml.ParserPool;
import org.opensaml.saml.common.binding.security.impl.MessageLifetimeSecurityHandler;
import org.opensaml.saml.common.binding.security.impl.MessageReplaySecurityHandler;

public final class SamlBindingAdapterFactory {

    private final ParserPool samlParserPool;
    private final KeyStoreLoader keyStoreLoader;
    private final MessageLifetimeSecurityHandler issueInstantHandler;
    private final MessageReplaySecurityHandler replayHandler;
    private final String issuerEntityName;

    public SamlBindingAdapterFactory(ParserPool samlParserPool,
                                     KeyStoreLoader keyStoreLoader,
                                     MessageLifetimeSecurityHandler issueInstantHandler,
                                     MessageReplaySecurityHandler replayHandler,
                                     String issuerEntityName) {
        this.samlParserPool = samlParserPool;
        this.keyStoreLoader = keyStoreLoader;
        this.issueInstantHandler = issueInstantHandler;
        this.replayHandler = replayHandler;
        this.issuerEntityName = issuerEntityName;
    }

    public ExtractPostBindingAdapter postExtractor() {
        ExtractPostBindingAdapter adapter = new ExtractPostBindingAdapter(samlParserPool);
        adapter.setIssueInstantHandler(issueInstantHandler);
        adapter.setReplayHandler(replayHandler);
        adapter.setKeyStoreLoader(keyStoreLoader);
        return adapter;
    }

    public ExtractRedirectBindingAdapter redirectExtractor() {
        ExtractRedirectBindingAdapter adapter = new ExtractRedirectBindingAdapter(samlParserPool);
        adapter.setIssueInstantHandler(issueInstantHandler);
        adapter.setReplayHandler(replayHandler);
        adapter.setKeyStoreLoader(keyStoreLoader);
        return adapter;
    }

    public PostBindingAdapter postBindingAdapter() {
        PostBindingAdapter adapter = new PostBindingAdapter();
        adapter.setIssuerEntityName(issuerEntityName);
        return adapter;
    }
}