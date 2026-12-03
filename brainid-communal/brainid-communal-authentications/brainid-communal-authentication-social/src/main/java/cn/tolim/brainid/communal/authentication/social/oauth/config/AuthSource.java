package cn.tolim.brainid.communal.authentication.social.oauth.config;

import cn.tolim.brainid.communal.authentication.social.oauth.enums.AuthResponseStatus;
import cn.tolim.brainid.communal.authentication.social.oauth.exception.AuthException;
import cn.tolim.brainid.communal.authentication.social.oauth.request.AuthDefaultRequest;

public interface AuthSource {

    String authorize();

    String accessToken();

    String userInfo();

    default String revoke() {
        throw new AuthException(AuthResponseStatus.UNSUPPORTED);
    }

    default String refresh() {
        throw new AuthException(AuthResponseStatus.UNSUPPORTED);
    }

    default String getName() {
        if (this instanceof Enum<?>) {
            return String.valueOf(this);
        }
        return this.getClass().getSimpleName();
    }

    Class<? extends AuthDefaultRequest> getTargetClass();
}
