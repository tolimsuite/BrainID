package cn.tolim.brainid.communal.web.json;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class ApiJsonMapperCustomizerTest {

    private final JsonMapper jsonMapper = customizedMapper();

    @Test
    void serializesLongValuesAsStrings() {
        String json = jsonMapper.writeValueAsString(new LongPayload(9007199254740993L, 42L));

        assertThat(json).isEqualTo("{\"id\":\"9007199254740993\",\"count\":\"42\"}");
    }

    @Test
    void readsLongValuesFromStrings() {
        LongPayload payload = jsonMapper.readValue("{\"id\":\"9007199254740993\",\"count\":\"42\"}", LongPayload.class);

        assertThat(payload.id()).isEqualTo(9007199254740993L);
        assertThat(payload.count()).isEqualTo(42L);
    }

    @Test
    void normalizesTimestampsToIso8601Utc() {
        TimestampPayload payload = new TimestampPayload(
                Instant.parse("2026-01-02T03:04:05.123Z"),
                OffsetDateTime.parse("2026-01-02T11:04:05+08:00"),
                ZonedDateTime.of(2026, 1, 2, 11, 4, 5, 0, ZoneId.of("Asia/Shanghai")));

        String json = jsonMapper.writeValueAsString(payload);

        assertThat(json)
                .isEqualTo("{\"instant\":\"2026-01-02T03:04:05.123Z\","
                        + "\"offset\":\"2026-01-02T03:04:05Z\","
                        + "\"zoned\":\"2026-01-02T03:04:05Z\"}");
    }

    @Test
    void keepsLocalDateTimeIsoOrderedWithoutZone() {
        LocalTimestampPayload payload = new LocalTimestampPayload(LocalDateTime.of(2026, 1, 2, 3, 4, 5));

        assertThat(jsonMapper.writeValueAsString(payload)).isEqualTo("{\"local\":\"2026-01-02T03:04:05\"}");
    }

    private static JsonMapper customizedMapper() {
        JsonMapper.Builder builder = JsonMapper.builder();
        new ApiJsonMapperCustomizer().customize(builder);
        return builder.build();
    }

    private record LongPayload(Long id, long count) {
    }

    private record TimestampPayload(Instant instant, OffsetDateTime offset, ZonedDateTime zoned) {
    }

    private record LocalTimestampPayload(LocalDateTime local) {
    }
}