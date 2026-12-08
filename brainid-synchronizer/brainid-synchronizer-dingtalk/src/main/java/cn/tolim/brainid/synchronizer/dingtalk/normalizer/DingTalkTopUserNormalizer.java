package cn.tolim.brainid.synchronizer.dingtalk.normalizer;

import cn.tolim.brainid.core.identity.external.ExternalIdentity;
import cn.tolim.brainid.core.identity.external.ExternalIdentityProfile;
import cn.tolim.brainid.synchronizer.dingtalk.model.DingTalkTopUser;

public final class DingTalkTopUserNormalizer {

    private static final String PROVIDER = "dingtalk";

    public ExternalIdentityProfile normalize(DingTalkTopUser user) {
        if (user == null) {
            throw new IllegalArgumentException("dingtalk top user must not be null");
        }
        return new ExternalIdentityProfile(
                new ExternalIdentity(PROVIDER, externalId(user)),
                user.name(),
                user.email(),
                user.mobile());
    }

    private static String externalId(DingTalkTopUser user) {
        String unionId = present(user.unionId());
        if (unionId != null) {
            return unionId;
        }
        String userId = present(user.userId());
        if (userId == null) {
            throw new IllegalArgumentException("dingtalk top user is missing unionId and userId");
        }
        return userId;
    }

    private static String present(String value) {
        if (value == null) {
            return null;
        }
        String stripped = value.strip();
        return stripped.isEmpty() ? null : stripped;
    }
}