package cn.tolim.brainid.communal.data.eventsourcing;

import cn.tolim.brainid.communal.core.error.ValidationException;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EventDraftTest {

    @Test
    void serializesPayloadAndMetadataMaps() {
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("source", "import");
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("username", "ada");

        EventDraft draft = EventDraft.of("UserCreated", payload, metadata);

        assertThat(draft.payloadJson()).isEqualTo("{\"username\":\"ada\"}");
        assertThat(draft.metadataJson()).isEqualTo("{\"source\":\"import\"}");
    }

    @Test
    void keepsRawJsonPayloadFromOfJson() {
        EventDraft draft = EventDraft.ofJson("UserRenamed", "{\"name\":\"Ada\"}");

        assertThat(draft.payloadJson()).isEqualTo("{\"name\":\"Ada\"}");
        assertThat(draft.metadataJson()).isNull();
    }

    @Test
    void rejectsBlankEventType() {
        assertThatThrownBy(() -> EventDraft.ofJson(" ", "{}"))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("EVENT_DRAFT_INVALID"));
    }

    @Test
    void rejectsBlankPayload() {
        assertThatThrownBy(() -> EventDraft.ofJson("UserCreated", ""))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("EVENT_DRAFT_INVALID"));
    }
}