package cn.tolim.brainid.communal.authentication.social.service;

import cn.tolim.brainid.communal.authentication.core.jwt.AuthJwt;
import cn.tolim.brainid.communal.authentication.social.model.QrCodeViews;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthCallback;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthToken;
import cn.tolim.brainid.communal.authentication.social.oauth.model.AuthUser;
import cn.tolim.brainid.communal.authentication.social.oauth.request.AuthRequest;
import cn.tolim.brainid.communal.core.api.ApiVersion;
import cn.tolim.brainid.communal.data.social.entity.SocialsProvider;
import cn.tolim.brainid.communal.datasource.cache.impl.InMemoryMomentaryService;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class QrCodeLoginServiceTest {

    private static final String ORIGIN = "https://oauth.example.com";

    private static QrCodeLoginService service() {
        return new QrCodeLoginService(
                new InMemoryMomentaryService(),
                new FakeProviderService(Set.of("wecom", "feishu", "dingtalk")));
    }

    private static AuthJwt token() {
        return new AuthJwt("session-1", "Bearer", "access", "refresh", 3600, null,
                "user-1", "alice", "alice", "Alice", "alice@example.com",
                "inst-1", "Example", 0, List.of("ROLE_USER"));
    }

    @Test
    void createsPendingTicketWithScanUrl() {
        QrCodeLoginService service = service();

        QrCodeViews.Ticket ticket = service.create("inst-1", ORIGIN);

        assertThat(ticket.pollToken()).isNotBlank();
        assertThat(ticket.expiresIn()).isEqualTo(300);
        assertThat(ticket.scanUrl())
                .isEqualTo(ORIGIN + ApiVersion.PREFIX + "/sign/logon/qrcode/scan/" + ticket.ticket());
        assertThat(service.poll(ticket.ticket(), ticket.pollToken()).status())
                .isEqualTo(QrCodeLoginService.STATUS_PENDING);
    }

    @Test
    void routesUserAgentToProvider() {
        QrCodeLoginService service = service();

        assertThat(service.authorizeUrl(service.create("inst-1", ORIGIN).ticket(),
                "Mozilla/5.0 wxwork/4.1", ORIGIN))
                .startsWith("https://wecom.example/authorize?state=");
        assertThat(service.authorizeUrl(service.create("inst-1", ORIGIN).ticket(),
                "Mozilla/5.0 Lark/7.0", ORIGIN))
                .startsWith("https://feishu.example/authorize?state=");
        assertThat(service.authorizeUrl(service.create("inst-1", ORIGIN).ticket(),
                "Mozilla/5.0 DingTalk/7.0", ORIGIN))
                .startsWith("https://dingtalk.example/authorize?state=");
        assertThat(service.authorizeUrl(service.create("inst-1", ORIGIN).ticket(),
                "Mozilla/5.0 Safari", ORIGIN))
                .isNull();
    }

    @Test
    void authorizedTicketIsConsumedOnce() {
        QrCodeLoginService service = service();
        QrCodeViews.Ticket ticket = service.create("inst-1", ORIGIN);
        AuthJwt token = token();

        assertThat(service.complete(ticket.ticket(), token)).isTrue();
        QrCodeViews.Status first = service.poll(ticket.ticket(), ticket.pollToken());
        assertThat(first.status()).isEqualTo(QrCodeLoginService.STATUS_AUTHORIZED);
        assertThat(first.token()).isSameAs(token);
        assertThat(service.poll(ticket.ticket(), ticket.pollToken()).status())
                .isEqualTo(QrCodeLoginService.STATUS_EXPIRED);
    }

    @Test
    void rejectsInvalidPollTokenAndCompletesOnlyKnownTickets() {
        QrCodeLoginService service = service();
        QrCodeViews.Ticket ticket = service.create("inst-1", ORIGIN);

        assertThat(service.poll(ticket.ticket(), "wrong-token").status())
                .isEqualTo(QrCodeLoginService.STATUS_INVALID);
        assertThat(service.complete("missing-ticket", token())).isFalse();
    }

    private static final class FakeProviderService extends SocialSignOnProviderService {
        private final Set<String> providers;

        private FakeProviderService(Set<String> providers) {
            super(null);
            this.providers = providers;
        }

        @Override
        public SocialsProvider get(String instId, String provider) {
            if (!providers.contains(provider)) {
                return null;
            }
            SocialsProvider socialsProvider = new SocialsProvider();
            socialsProvider.setProvider(provider);
            return socialsProvider;
        }

        @Override
        public AuthRequest getAuthRequestWithRedirect(String instId, String provider,
                                                      String redirectUri) {
            return new FakeAuthRequest(provider);
        }
    }

    private record FakeAuthRequest(String provider) implements AuthRequest {

        @Override
        public String authorize(String state) {
            return "https://" + provider + ".example/authorize?state=" + state;
        }

        @Override
        public AuthToken getAccessToken(AuthCallback authCallback) {
            throw new UnsupportedOperationException();
        }

        @Override
        public AuthUser getUserInfo(AuthToken authToken) {
            throw new UnsupportedOperationException();
        }
    }
}
