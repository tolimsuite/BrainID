package cn.tolim.brainid.communal.data.event;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class EventAuditFilterTest {

    private static final String PREFIX = "/apis/brainid.tolim.cn/v1alpha1";

    private final RecordingDispatcher dispatcher = new RecordingDispatcher();

    private final EventAuditFilter filter = new EventAuditFilter(dispatcher,
            request -> new AuditActor("user-1", "alice", "inst-1"), "");

    @Test
    void auditsAuthEndpointsUnderTheApiPrefix() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST",
                PREFIX + "/login/signin");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (ignoredRequest, ignoredResponse) ->
                ((MockHttpServletResponse) ignoredResponse).setStatus(200));

        assertThat(dispatcher.events).singleElement().satisfies(event -> {
            assertThat(event.instId()).isEqualTo("inst-1");
            assertThat(event.actorId()).isEqualTo("user-1");
            assertThat(event.aggregateId()).isEqualTo("POST " + PREFIX + "/login/signin");
            assertThat(event.payload())
                    .containsEntry("method", "POST")
                    .containsEntry("path", PREFIX + "/login/signin")
                    .containsEntry("status", 200);
        });
    }

    @Test
    void recordsTheStatusWrittenByAnAuthFailure() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST",
                PREFIX + "/users");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, (ignoredRequest, ignoredResponse) ->
                ((MockHttpServletResponse) ignoredResponse).setStatus(401));

        assertThat(dispatcher.events).singleElement()
                .satisfies(event -> assertThat(event.payload()).containsEntry("status", 401));
    }

    @Test
    void ignoresReadsAndPathsOutsideTheApiPrefix() throws Exception {
        filter.doFilter(new MockHttpServletRequest("GET", PREFIX + "/users"),
                new MockHttpServletResponse(), (request, response) -> {
                });
        filter.doFilter(new MockHttpServletRequest("POST", "/actuator/shutdown"),
                new MockHttpServletResponse(), (request, response) -> {
                });

        assertThat(dispatcher.events).isEmpty();
    }

    @Test
    void fallsBackToTheConfiguredAnonymousInstance() throws Exception {
        EventAuditFilter anonymous = new EventAuditFilter(dispatcher, request -> AuditActor.NONE,
                "inst-public");

        anonymous.doFilter(new MockHttpServletRequest("POST", PREFIX + "/login/signin"),
                new MockHttpServletResponse(), (request, response) -> {
                });

        assertThat(dispatcher.events).singleElement()
                .satisfies(event -> {
                    assertThat(event.instId()).isEqualTo("inst-public");
                    assertThat(event.actorId()).isEqualTo("anonymous");
                    assertThat(event.actorName()).isEqualTo("anonymous");
                });
    }

    private record RecordedEvent(String instId, String orgId, String actorId, String actorName,
                                 String eventType, String aggregate, String aggregateId,
                                 Map<String, Object> payload) {
    }

    private static final class RecordingDispatcher extends AuditEventDispatcher {

        private final List<RecordedEvent> events = new ArrayList<>();

        private RecordingDispatcher() {
            super(mock(AuditEventPublisher.class), 1, 1);
        }

        @Override
        public void publish(String instId, String orgId, String actorId, String actorName,
                            String eventType, String aggregate, String aggregateId,
                            Map<String, Object> payload) {
            events.add(new RecordedEvent(instId, orgId, actorId, actorName, eventType, aggregate,
                    aggregateId, payload));
        }
    }
}