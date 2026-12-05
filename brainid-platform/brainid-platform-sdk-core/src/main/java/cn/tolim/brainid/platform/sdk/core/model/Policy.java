package cn.tolim.brainid.platform.sdk.core.model;

import com.fasterxml.jackson.annotation.JsonAlias;

public record Policy(
        String id,
        String ptype,
        @JsonAlias("v0") String sub,
        @JsonAlias("v1") String dom,
        @JsonAlias("v2") String obj,
        @JsonAlias("v3") String act,
        @JsonAlias("v4") String eft) {
}