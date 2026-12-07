package cn.tolim.brainid.communal.protocol.saml20.saml;

import net.shibboleth.shared.component.ComponentInitializationException;
import net.shibboleth.shared.xml.impl.BasicParserPool;
import org.opensaml.core.config.InitializationException;
import org.opensaml.core.config.InitializationService;
import org.opensaml.core.xml.config.XMLObjectProviderRegistrySupport;

public final class SamlBootstrap {

    private static boolean initialized;

    private SamlBootstrap() {
    }

    public static synchronized void initialize() {
        if (initialized) {
            return;
        }
        // shib-support 9.3 needs this compatibility switch with commons-codec 1.23 strict decoding.
        System.setProperty("net.shibboleth.shared.codec.base64.sanitizeWhitespace", "true");
        try {
            InitializationService.initialize();
            if (XMLObjectProviderRegistrySupport.getParserPool() == null) {
                BasicParserPool parserPool = new BasicParserPool();
                parserPool.setNamespaceAware(true);
                parserPool.initialize();
                XMLObjectProviderRegistrySupport.setParserPool(parserPool);
            }
            initialized = true;
        } catch (InitializationException | ComponentInitializationException e) {
            throw new IllegalStateException("Unable to initialize OpenSAML", e);
        }
    }
}