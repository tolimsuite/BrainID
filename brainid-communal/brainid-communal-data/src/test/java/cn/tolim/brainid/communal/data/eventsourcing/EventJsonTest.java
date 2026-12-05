package cn.tolim.brainid.communal.data.eventsourcing;

import cn.tolim.brainid.communal.core.error.ValidationException;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EventJsonTest {

    @Test
    void writesNestedObjectsAndCollectionsAsJson() {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("username", "ada");
        payload.put("roles", List.of("admin", "user"));
        payload.put("profile", Map.of("active", true));

        assertThat(EventJson.write(payload))
                .isEqualTo("{\"username\":\"ada\",\"roles\":[\"admin\",\"user\"],"
                        + "\"profile\":{\"active\":true}}");
    }

    @Test
    void readsEscapedTextBackIntoAMap() {
        String json = EventJson.write(Map.of("note", "line\n\"quoted\""));

        assertThat(EventJson.readObject(json)).containsEntry("note", "line\n\"quoted\"");
    }

    @Test
    void rejectsJsonThatIsNotAnObject() {
        assertThatThrownBy(() -> EventJson.readObject("[1,2]"))
                .isInstanceOfSatisfying(ValidationException.class,
                        exception -> assertThat(exception.getCode())
                                .isEqualTo("EVENT_PAYLOAD_INVALID"));
    }
}