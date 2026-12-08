package cn.tolim.brainid.communal.sensitive.serializer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import cn.tolim.brainid.communal.sensitive.annotation.Sensitive;
import cn.tolim.brainid.communal.sensitive.config.SensitiveConfiguration;
import cn.tolim.brainid.communal.sensitive.mask.MaskType;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class SensitiveSerializerTest {

    private final JsonMapper mapper = JsonMapper.builder().build();

    @Test
    void masksRecordComponentsAnnotatedWithSensitive() {
        SensitiveRecord value = new SensitiveRecord(
                "alice@example.com", "13800138000", "张三丰", "110101199003071234");

        JsonNode json = mapper.readTree(mapper.writeValueAsString(value));

        assertThat(json.get("email").asString()).isEqualTo("a***@example.com");
        assertThat(json.get("phone").asString()).isEqualTo("138****8000");
        assertThat(json.get("name").asString()).isEqualTo("张**");
        assertThat(json.get("idCard").asString()).isEqualTo("110101********1234");
    }

    @Test
    void masksPropertiesAnnotatedOnGetters() {
        GetterAnnotatedBean value = new GetterAnnotatedBean(
                "alice@example.com", "13800138000", "张三丰", "110101199003071234");

        JsonNode json = mapper.readTree(mapper.writeValueAsString(value));

        assertThat(json.get("email").asString()).isEqualTo("a***@example.com");
        assertThat(json.get("phone").asString()).isEqualTo("138****8000");
        assertThat(json.get("name").asString()).isEqualTo("张**");
        assertThat(json.get("idCard").asString()).isEqualTo("110101********1234");
    }

    @Test
    void serializesNullSensitiveValuesAsNull() {
        JsonNode json = mapper.readTree(mapper.writeValueAsString(new SensitiveRecord(null, null, null, null)));

        assertThat(json.get("email").isNull()).isTrue();
        assertThat(json.get("phone").isNull()).isTrue();
        assertThat(json.get("name").isNull()).isTrue();
        assertThat(json.get("idCard").isNull()).isTrue();
    }

    @Test
    void leavesBlankSensitiveValuesUnchanged() {
        JsonNode json = mapper.readTree(mapper.writeValueAsString(new SensitiveRecord("", "   ", "\t\n", "")));

        assertThat(json.get("email").asString()).isEmpty();
        assertThat(json.get("phone").asString()).isEqualTo("   ");
        assertThat(json.get("name").asString()).isEqualTo("\t\n");
        assertThat(json.get("idCard").asString()).isEmpty();
    }

    @Test
    void leavesPropertiesWithoutSensitiveAnnotationUnchanged() {
        JsonNode json = mapper.readTree(mapper.writeValueAsString(
                new MixedRecord("alice@example.com", "Alice", "13800138000")));

        assertThat(json.get("email").asString()).isEqualTo("a***@example.com");
        assertThat(json.get("displayName").asString()).isEqualTo("Alice");
        assertThat(json.get("phone").asString()).isEqualTo("138****8000");
    }

    @Test
    void masksAnnotatedPropertiesWhenTheSensitiveModuleIsRegistered() {
        JsonMapper configured = JsonMapper.builder().addModule(SensitiveConfiguration.module()).build();

        JsonNode json = configured.readTree(configured.writeValueAsString(
                new SensitiveRecord("alice@example.com", "13800138000", "张三丰", "110101199003071234")));

        assertThat(json.get("email").asString()).isEqualTo("a***@example.com");
        assertThat(json.get("phone").asString()).isEqualTo("138****8000");
        assertThat(json.get("name").asString()).isEqualTo("张**");
        assertThat(json.get("idCard").asString()).isEqualTo("110101********1234");
        assertThat(configured.registeredModules()).anyMatch(SensitiveModule.class::isInstance);
    }

    @Test
    void rejectsSensitiveAnnotationOnNonStringProperty() {
        assertThatThrownBy(() -> mapper.writeValueAsString(new NumericSensitiveRecord(42)))
                .hasRootCauseInstanceOf(IllegalArgumentException.class)
                .hasRootCauseMessage("SensitiveSerializer supports String values only, got java.lang.Integer");
    }

    record SensitiveRecord(
            @Sensitive(MaskType.EMAIL) String email,
            @Sensitive(MaskType.PHONE) String phone,
            @Sensitive(MaskType.NAME) String name,
            @Sensitive(MaskType.ID_CARD) String idCard) {
    }

    record MixedRecord(
            @Sensitive(MaskType.EMAIL) String email,
            String displayName,
            @Sensitive(MaskType.PHONE) String phone) {
    }

    record NumericSensitiveRecord(@Sensitive(MaskType.ID_CARD) Integer code) {
    }

    static final class GetterAnnotatedBean {

        private final String email;
        private final String phone;
        private final String name;
        private final String idCard;

        GetterAnnotatedBean(String email, String phone, String name, String idCard) {
            this.email = email;
            this.phone = phone;
            this.name = name;
            this.idCard = idCard;
        }

        @Sensitive(MaskType.EMAIL)
        public String getEmail() {
            return email;
        }

        @Sensitive(MaskType.PHONE)
        public String getPhone() {
            return phone;
        }

        @Sensitive(MaskType.NAME)
        public String getName() {
            return name;
        }

        @Sensitive(MaskType.ID_CARD)
        public String getIdCard() {
            return idCard;
        }
    }
}