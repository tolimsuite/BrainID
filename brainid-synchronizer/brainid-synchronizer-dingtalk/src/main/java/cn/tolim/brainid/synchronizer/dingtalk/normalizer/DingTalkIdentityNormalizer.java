package cn.tolim.brainid.synchronizer.dingtalk.normalizer;

import cn.tolim.brainid.core.identity.external.ExternalIdentity;
import cn.tolim.brainid.core.identity.external.ExternalIdentityProfile;
import com.aliyun.dingtalkcontact_1_0.models.GetUserResponseBody;

public final class DingTalkIdentityNormalizer {

    private static final String PROVIDER = "dingtalk";

    public ExternalIdentityProfile normalize(GetUserResponseBody user) {
        if (user == null) {
            throw new IllegalArgumentException("dingtalk user must not be null");
        }
        return new ExternalIdentityProfile(
                new ExternalIdentity(PROVIDER, externalId(user)),
                user.getNick(),
                user.getEmail(),
                user.getMobile());
    }

    private static String externalId(GetUserResponseBody user) {
        String unionId = present(user.getUnionId());
        if (unionId != null) {
            return unionId;
        }
        String openId = present(user.getOpenId());
        if (openId == null) {
            throw new IllegalArgumentException("dingtalk user is missing unionId and openId");
        }
        return openId;
    }

    private static String present(String value) {
        if (value == null) {
            return null;
        }
        String stripped = value.strip();
        return stripped.isEmpty() ? null : stripped;
    }
}