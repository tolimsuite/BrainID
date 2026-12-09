package cn.tolim.brainid.authentication.feishu.state;

import java.time.Duration;

import cn.tolim.brainid.authentication.core.state.AuthorizationStateStore;
import cn.tolim.brainid.authentication.feishu.error.FeishuAuthorizationStateException;
import cn.tolim.brainid.communal.cache.store.Cache;
import cn.tolim.brainid.communal.crypto.digest.Digests;
import cn.tolim.brainid.communal.crypto.random.RandomTokens;

public final class FeishuAuthorizationStateStore extends AuthorizationStateStore {

    public FeishuAuthorizationStateStore(
            Cache cache, Digests digests, RandomTokens randomTokens, Duration ttl) {
        super(cache, digests, randomTokens, ttl,
                "feishu_authorization_state", FeishuAuthorizationStateException::new);
    }
}