package cn.tolim.brainid.sso.sessionapi;

import cn.tolim.brainid.communal.authentication.core.SignPrincipal;
import cn.tolim.brainid.communal.data.common.entity.WebConstants;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SessionApiControllerTest {

    private final SessionApiService sessionApiService = mock(SessionApiService.class);
    private final SessionApiController controller = new SessionApiController(sessionApiService);

    @Test
    void createReturnsCreatedWithTheSessionLocation() {
        SessionApiViews.Created created =
                new SessionApiViews.Created("id-1", "token-1", Instant.parse("2026-01-02T03:04:05Z"));
        when(sessionApiService.create(any())).thenReturn(created);

        ResponseEntity<SessionApiViews.Created> response =
                controller.create(new SessionApiViews.CreateRequest(null));

        assertThat(response.getStatusCode().value()).isEqualTo(201);
        assertThat(response.getHeaders().getLocation())
                .hasToString("/apis/brainid.tolim.cn/v1alpha1/session/id-1");
        assertThat(response.getBody()).isEqualTo(created);
    }

    @Test
    void challengePassesTheSessionTokenHeader() {
        SessionApiViews.Challenge challenge =
                new SessionApiViews.Challenge("id-1", "password", "verified", null);
        SessionApiViews.ChallengeRequest request =
                new SessionApiViews.ChallengeRequest("password", null, "secret");
        when(sessionApiService.challenge("id-1", "token-1", request)).thenReturn(challenge);

        SessionApiViews.Challenge result = controller.challenge("id-1", "token-1", request);

        assertThat(result).isSameAs(challenge);
        verify(sessionApiService).challenge("id-1", "token-1", request);
    }

    @Test
    void submitPassesTheSessionTokenHeader() {
        SessionApiViews.Established established = new SessionApiViews.Established(
                "session-1", "user-1", "alice", "Alice", Instant.parse("2026-01-02T04:04:05Z"),
                0, null);
        SessionApiViews.SubmitRequest request = new SessionApiViews.SubmitRequest("123456");
        when(sessionApiService.submit("id-1", "token-1", request)).thenReturn(established);

        SessionApiViews.Established result = controller.submit("id-1", "token-1", request);

        assertThat(result).isSameAs(established);
    }

    @Test
    void getResolvesTheAuthenticatedUserFromTheHttpSession() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        UserInfo user = new UserInfo();
        user.setId("user-1");
        request.getSession().setAttribute(WebConstants.AUTHENTICATION,
                new UsernamePasswordAuthenticationToken(new SignPrincipal(user),
                        "PASSWORD", List.of()));
        SessionApiViews.SessionView view = new SessionApiViews.SessionView(
                "id-1", "pending", "user-1", "alice", Instant.parse("2026-01-02T03:14:05Z"),
                List.of());
        when(sessionApiService.get("id-1", null, user)).thenReturn(view);

        SessionApiViews.SessionView result = controller.get("id-1", null, request);

        assertThat(result).isSameAs(view);
        verify(sessionApiService).get("id-1", null, user);
    }

    @Test
    void getPassesAnAnonymousCallerAsNull() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        SessionApiViews.SessionView view = new SessionApiViews.SessionView(
                "id-1", "pending", null, null, Instant.parse("2026-01-02T03:14:05Z"),
                List.of());
        when(sessionApiService.get("id-1", "token-1", null)).thenReturn(view);

        controller.get("id-1", "token-1", request);

        verify(sessionApiService).get("id-1", "token-1", null);
    }

    @Test
    void deleteReturnsNoContent() {
        ResponseEntity<Void> response = controller.delete("id-1", "token-1",
                new MockHttpServletRequest());

        assertThat(response.getStatusCode().value()).isEqualTo(204);
        verify(sessionApiService).delete("id-1", "token-1", null);
    }

    @Test
    void listDelegatesPaginationAndTheCurrentUser() {
        UserInfo administrator = new UserInfo();
        administrator.setId("admin-1");
        SessionApiViews.SessionPage page = new SessionApiViews.SessionPage(
                1, 20, 0, 0, List.of());
        when(sessionApiService.list(administrator, 1, 20)).thenReturn(page);

        SessionApiViews.SessionPage result = controller.list(1, 20, administrator);

        assertThat(result).isSameAs(page);
    }
}