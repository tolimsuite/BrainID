package cn.tolim.brainid.communal.sensitive.config;

import cn.tolim.brainid.communal.sensitive.serializer.SensitiveModule;

public final class SensitiveConfiguration {

    public static SensitiveModule module() {
        return new SensitiveModule();
    }

    private SensitiveConfiguration() {
    }
}