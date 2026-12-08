package cn.tolim.brainid.communal.sensitive.serializer;

import tools.jackson.databind.module.SimpleModule;

public final class SensitiveModule extends SimpleModule {

    public SensitiveModule() {
        super("sensitive");
    }
}