package cn.tolim.brainid.protocol.saml2.config;

import org.apache.xml.security.Init;
import org.opensaml.core.config.InitializationException;
import org.opensaml.core.config.InitializationService;

public final class SamlOpenSaml {

    private static final Object LOCK = new Object();

    private static volatile boolean initialized;

    public static void initialize() {
        if (initialized) {
            return;
        }
        synchronized (LOCK) {
            if (initialized) {
                return;
            }
            initializeOnce();
            initialized = true;
        }
    }

    private static void initializeOnce() {
        try {
            InitializationService.initialize();
        } catch (InitializationException e) {
            throw new IllegalStateException("cannot initialize OpenSAML", e);
        }
        if (!Init.isInitialized()) {
            Init.init();
        }
    }

    private SamlOpenSaml() {
    }
}