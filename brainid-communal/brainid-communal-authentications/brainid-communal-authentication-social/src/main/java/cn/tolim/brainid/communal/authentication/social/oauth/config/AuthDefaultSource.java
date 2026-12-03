package cn.tolim.brainid.communal.authentication.social.oauth.config;

import cn.tolim.brainid.communal.authentication.social.oauth.enums.AuthResponseStatus;
import cn.tolim.brainid.communal.authentication.social.oauth.exception.AuthException;
import cn.tolim.brainid.communal.authentication.social.oauth.request.AuthDefaultRequest;
import cn.tolim.brainid.communal.authentication.social.oauth.request.AuthDingTalkRequest;
import cn.tolim.brainid.communal.authentication.social.oauth.request.AuthFeishuRequest;
import cn.tolim.brainid.communal.authentication.social.oauth.request.AuthWeChatOpenRequest;
import cn.tolim.brainid.communal.authentication.social.oauth.request.AuthWeComRequest;

import java.util.Locale;

public enum AuthDefaultSource implements AuthSource {

    WECHAT_OPEN {
        @Override
        public String authorize() {
            return "https://open.weixin.qq.com/connect/qrconnect";
        }

        @Override
        public String accessToken() {
            return "https://api.weixin.qq.com/sns/oauth2/access_token";
        }

        @Override
        public String userInfo() {
            return "https://api.weixin.qq.com/sns/userinfo";
        }

        @Override
        public String refresh() {
            return "https://api.weixin.qq.com/sns/oauth2/refresh_token";
        }

        @Override
        public Class<? extends AuthDefaultRequest> getTargetClass() {
            return AuthWeChatOpenRequest.class;
        }
    },

    DINGTALK {
        @Override
        public String authorize() {
            return "https://oapi.dingtalk.com/connect/qrconnect";
        }

        @Override
        public String accessToken() {
            throw new AuthException(AuthResponseStatus.UNSUPPORTED);
        }

        @Override
        public String userInfo() {
            return "https://oapi.dingtalk.com/sns/getuserinfo_bycode";
        }

        @Override
        public Class<? extends AuthDefaultRequest> getTargetClass() {
            return AuthDingTalkRequest.class;
        }
    },

    FEISHU {
        @Override
        public String authorize() {
            return "https://passport.feishu.cn/suite/passport/oauth/authorize";
        }

        @Override
        public String accessToken() {
            return "https://passport.feishu.cn/suite/passport/oauth/token";
        }

        @Override
        public String userInfo() {
            return "https://passport.feishu.cn/suite/passport/oauth/userinfo";
        }

        @Override
        public String refresh() {
            return "https://passport.feishu.cn/suite/passport/oauth/token";
        }

        @Override
        public Class<? extends AuthDefaultRequest> getTargetClass() {
            return AuthFeishuRequest.class;
        }
    },

    WECOM {
        @Override
        public String authorize() {
            return "https://open.weixin.qq.com/connect/oauth2/authorize";
        }

        @Override
        public String accessToken() {
            return "https://qyapi.weixin.qq.com/cgi-bin/gettoken";
        }

        @Override
        public String userInfo() {
            return "https://qyapi.weixin.qq.com/cgi-bin/auth/getuserinfo";
        }

        @Override
        public Class<? extends AuthDefaultRequest> getTargetClass() {
            return AuthWeComRequest.class;
        }
    };

    public static AuthDefaultSource resolve(String provider) {
        if (provider == null || provider.isBlank()) {
            throw new AuthException("Unsupported provider: " + provider);
        }
        String normalized = provider.replace("_", "").toLowerCase(Locale.ROOT);
        for (AuthDefaultSource value : values()) {
            if (value.name().replace("_", "").toLowerCase(Locale.ROOT).equals(normalized)) {
                return value;
            }
        }
        throw new AuthException("Unsupported provider: " + provider);
    }
}
