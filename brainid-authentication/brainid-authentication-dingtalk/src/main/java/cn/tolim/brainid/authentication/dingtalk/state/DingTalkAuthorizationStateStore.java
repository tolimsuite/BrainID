package cn.tolim.brainid.authentication.dingtalk.state;

import java.time.Duration;

import cn.tolim.brainid.authentication.core.state.AuthorizationStateStore;
import cn.tolim.brainid.authentication.dingtalk.error.DingTalkAuthorizationStateException;
import cn.tolim.brainid.communal.cache.store.Cache;
import cn.tolim.brainid.communal.crypto.digest.Digests;
import cn.tolim.brainid.communal.crypto.random.RandomTokens;

public final class DingTalkAuthorizationStateStore extends AuthorizationStateStore {

    public DingTalkAuthorizationStateStore(
            Cache cache, Digests digests, RandomTokens randomTokens, Duration ttl) {
        super(cache, digests, randomTokens, ttl,
                "dingtalk_authorization_state", DingTalkAuthorizationStateException::new);
    }
}