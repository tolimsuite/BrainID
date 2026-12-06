package cn.tolim.brainid.sso.wsfed;

public sealed interface WsFedOutcome {

    record Redirect(String location) implements WsFedOutcome {
    }

    record FormPost(String action, String wresult, String context) implements WsFedOutcome {
    }
}