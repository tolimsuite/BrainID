package cn.tolim.brainid.communal.core.id;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.Locale;
import java.util.UUID;

import org.junit.jupiter.api.Test;

class UuidsTest {

    @Test
    void generatesVersion7Uuid() {
        UUID uuid = Uuids.v7();

        assertThat(uuid.version()).isEqualTo(7);
        assertThat(uuid.variant()).isEqualTo(2);
    }

    @Test
    void embedsCurrentTimestamp() {
        long before = System.currentTimeMillis();
        UUID uuid = Uuids.v7();
        long after = System.currentTimeMillis();

        assertThat(uuid.getMostSignificantBits() >>> 16).isBetween(before, after);
    }

    @Test
    void generatesDistinctUuids() {
        assertThat(Uuids.v7()).isNotEqualTo(Uuids.v7());
    }

    @Test
    void convertsToHexAndBack() {
        UUID uuid = Uuids.v7();
        String hex = Uuids.hex(uuid);

        assertThat(hex).hasSize(32).matches("[0-9a-f]{32}");
        assertThat(Uuids.fromHex(hex)).isEqualTo(uuid);
    }

    @Test
    void rejectsMalformedHex() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> Uuids.fromHex("xyz"))
                .withMessage("hex must be 32 hexadecimal characters: xyz");
    }

    @Test
    void createsVersion7HexIds() {
        String first = Uuids.v7Hex();
        String second = Uuids.v7Hex();

        assertThat(first).hasSize(32).matches("[0-9a-f]{32}");
        assertThat(second).isNotEqualTo(first);
    }

    @Test
    void parsesUppercaseHex() {
        UUID uuid = Uuids.v7();

        assertThat(Uuids.fromHex(Uuids.hex(uuid).toUpperCase(Locale.ROOT))).isEqualTo(uuid);
    }

    @Test
    void rejectsDashedRepresentation() {
        String dashed = "018f4c62-6f5c-7d3e-9a1b-2c3d4e5f6071";

        assertThatIllegalArgumentException()
                .isThrownBy(() -> Uuids.fromHex(dashed))
                .withMessage("hex must be 32 hexadecimal characters: " + dashed);
    }

    @Test
    void rejectsHexOfWrongLength() {
        String hex = Uuids.v7Hex();

        assertThatIllegalArgumentException().isThrownBy(() -> Uuids.fromHex(hex.substring(1)));
        assertThatIllegalArgumentException().isThrownBy(() -> Uuids.fromHex(hex + "0"));
    }

    @Test
    void rejectsNullHex() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> Uuids.fromHex(null))
                .withMessage("hex must be 32 hexadecimal characters: null");
    }

    @Test
    void encodesVersionAndVariantInHex() {
        assertThat(Uuids.v7Hex()).matches("[0-9a-f]{12}7[0-9a-f]{3}[89ab][0-9a-f]{15}");
    }
}