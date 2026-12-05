package cn.tolim.brainid.communal.data.action;

public record ActionDraft(
        String appId,
        String name,
        String hookType,
        String expression,
        String endpoint,
        String secret,
        boolean enabled,
        int sortIndex) {
}