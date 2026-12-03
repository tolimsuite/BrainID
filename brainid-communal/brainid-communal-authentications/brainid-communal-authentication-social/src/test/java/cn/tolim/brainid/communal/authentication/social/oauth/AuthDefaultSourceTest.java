package cn.tolim.brainid.communal.authentication.social.oauth;

import cn.tolim.brainid.communal.authentication.social.oauth.config.AuthDefaultSource;
import cn.tolim.brainid.communal.authentication.social.oauth.exception.AuthException;
import cn.tolim.brainid.communal.authentication.social.oauth.request.AuthDingTalkRequest;
import cn.tolim.brainid.communal.authentication.social.oauth.request.AuthFeishuRequest;
import cn.tolim.brainid.communal.authentication.social.oauth.request.AuthWeChatOpenRequest;
import cn.tolim.brainid.communal.authentication.social.oauth.request.AuthWeComRequest;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AuthDefaultSourceTest {

    @Test
    void containsAllSupportedValues() {
        assertThat(Arrays.stream(AuthDefaultSource.values()).map(Enum::name))
                .containsExactly("WECHAT_OPEN", "DINGTALK", "FEISHU", "WECOM");
    }

    @Test
    void resolvesNamesCaseInsensitivelyWithOptionalSeparator() {
        assertThat(AuthDefaultSource.resolve("WeChatOpen")).isEqualTo(AuthDefaultSource.WECHAT_OPEN);
        assertThat(AuthDefaultSource.resolve("wechat_open")).isEqualTo(AuthDefaultSource.WECHAT_OPEN);
        assertThat(AuthDefaultSource.resolve("dingtalk")).isEqualTo(AuthDefaultSource.DINGTALK);
        assertThat(AuthDefaultSource.resolve("FEISHU")).isEqualTo(AuthDefaultSource.FEISHU);
        assertThat(AuthDefaultSource.resolve("wecom")).isEqualTo(AuthDefaultSource.WECOM);
    }

    @Test
    void rejectsUnknownProviderWithExplicitMessage() {
        assertThatThrownBy(() -> AuthDefaultSource.resolve("github"))
                .isInstanceOf(AuthException.class)
                .hasMessage("Unsupported provider: github");
    }

    @Test
    void exposesExpectedProviderClassesAndEndpoints() {
        assertThat(AuthDefaultSource.WECOM.getTargetClass()).isEqualTo(AuthWeComRequest.class);
        assertThat(AuthDefaultSource.WECHAT_OPEN.getTargetClass()).isEqualTo(AuthWeChatOpenRequest.class);
        assertThat(AuthDefaultSource.DINGTALK.getTargetClass()).isEqualTo(AuthDingTalkRequest.class);
        assertThat(AuthDefaultSource.FEISHU.getTargetClass()).isEqualTo(AuthFeishuRequest.class);
        assertThat(AuthDefaultSource.FEISHU.authorize())
                .isEqualTo("https://passport.feishu.cn/suite/passport/oauth/authorize");
        assertThat(AuthDefaultSource.FEISHU.accessToken())
                .isEqualTo("https://passport.feishu.cn/suite/passport/oauth/token");
        assertThat(AuthDefaultSource.FEISHU.userInfo())
                .isEqualTo("https://passport.feishu.cn/suite/passport/oauth/userinfo");
        assertThatThrownBy(AuthDefaultSource.DINGTALK::accessToken)
                .isInstanceOf(AuthException.class);
    }
}
