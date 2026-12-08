package cn.tolim.brainid.synchronizer.feishu.normalizer;

import cn.tolim.brainid.core.identity.external.ExternalIdentity;
import cn.tolim.brainid.core.identity.external.ExternalIdentityProfile;
import com.lark.oapi.service.contact.v3.model.User;

public final class FeishuIdentityNormalizer {

    private static final String PROVIDER = "feishu";

    // The contact API returns a null user body when the requested user is absent.
    public ExternalIdentityProfile normalize(User user) {
        if (user == null) {
            throw new IllegalArgumentException("feishu user must not be null");
        }
        ExternalIdentity identity = new ExternalIdentity(PROVIDER, externalId(user));
        return new ExternalIdentityProfile(identity, user.getName(), user.getEmail(), user.getMobile());
    }

    private static String externalId(User user) {
        String unionId = user.getUnionId();
        if (unionId != null && !unionId.isBlank()) {
            return unionId;
        }
        String openId = user.getOpenId();
        if (openId != null && !openId.isBlank()) {
            return openId;
        }
        throw new IllegalArgumentException("feishu user is missing union_id and open_id");
    }
}