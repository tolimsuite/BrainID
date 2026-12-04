package cn.tolim.brainid.communal.authentication.provider.autoconfigure;

import cn.tolim.brainid.communal.authentication.core.realm.AbstractAuthenticationRealm;
import cn.tolim.brainid.communal.authentication.core.session.SessionManager;
import cn.tolim.brainid.communal.authentication.provider.AbstractAuthenticationProvider;
import cn.tolim.brainid.communal.authentication.provider.impl.AppAuthenticationProvider;
import cn.tolim.brainid.communal.authentication.provider.impl.MobileAuthenticationProvider;
import cn.tolim.brainid.communal.authentication.provider.impl.NormalAuthenticationProvider;
import cn.tolim.brainid.communal.authentication.provider.impl.ScanCodeAuthenticationProvider;
import cn.tolim.brainid.communal.authentication.provider.impl.TrustedAuthenticationProvider;
import cn.tolim.brainid.communal.authentication.provider.twofactor.TwoFactorAuthenticationProvider;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuthnProviderAutoConfigurationTest {

    @Test
    void factoryBeanReceivesRealmAndSessionManagerFromContext() {
        AbstractAuthenticationRealm realm = mock(AbstractAuthenticationRealm.class);
        UserInfo user = new UserInfo();
        user.setId("user-1");
        when(realm.loadUserInfo("alice", "")).thenReturn(user);
        when(realm.loadUserInfoById("user-1")).thenReturn(user);

        AbstractAuthenticationProvider provider =
                new AuthnProviderAutoConfiguration().authenticationProvider(
                        provider(NormalAuthenticationProvider.class, "normal"),
                        provider(MobileAuthenticationProvider.class, "mobile"),
                        provider(TrustedAuthenticationProvider.class, "trusted"),
                        provider(ScanCodeAuthenticationProvider.class, "scancode"),
                        provider(AppAuthenticationProvider.class, "app"),
                        provider(TwoFactorAuthenticationProvider.class, "twofactor"),
                        realm,
                        mock(SessionManager.class));

        assertThat(provider.loadUserInfo("alice", "")).isSameAs(user);
        assertThat(provider.loadUserInfoById("user-1")).isSameAs(user);
    }

    private static <T extends AbstractAuthenticationProvider> T provider(
            Class<T> type, String name) {
        T provider = mock(type);
        when(provider.getProviderName()).thenReturn(name);
        return provider;
    }
}
