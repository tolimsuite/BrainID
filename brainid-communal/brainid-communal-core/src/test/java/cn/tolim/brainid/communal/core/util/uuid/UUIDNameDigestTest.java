package cn.tolim.brainid.communal.core.util.uuid;

import cn.tolim.brainid.communal.core.id.uuid.UUID;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class UUIDNameDigestTest {

    @Test
    void nameBasedUuidIsDeterministicWithNameVersionBits() {
        UUID first = UUID.fromName(UUID.nil, "brainid");
        UUID second = UUID.fromName(UUID.nil, "brainid");

        assertThat(first).isEqualTo(second);
        assertThat(first.toString()).isNotEqualTo(UUID.nil.toString());
        assertThat(first.toString().charAt(14)).isEqualTo('3');
    }
}
