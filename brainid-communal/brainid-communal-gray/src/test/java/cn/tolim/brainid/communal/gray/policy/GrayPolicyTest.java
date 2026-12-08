package cn.tolim.brainid.communal.gray.policy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.IntPredicate;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;

import cn.tolim.brainid.communal.gray.domain.GrayMode;

class GrayPolicyTest {

    private static final int THRESHOLD = 40;
    private static final int FULL_PERCENTAGE = 100;

    @Test
    void returnsFalseForEveryKeyInOffMode() {
        GrayPolicy policy = new GrayPolicy(GrayMode.OFF, FULL_PERCENTAGE, Set.of("tenant-a"));

        assertThat(policy.isGray("tenant-a")).isFalse();
        assertThat(policy.isGray("tenant-b")).isFalse();
    }

    @Test
    void returnsTrueForEveryKeyInAllMode() {
        GrayPolicy policy = new GrayPolicy(GrayMode.ALL, 0, Set.of());

        assertThat(policy.isGray("tenant-a")).isTrue();
        assertThat(policy.isGray("tenant-b")).isTrue();
    }

    @Test
    void acceptsAllowListedKey() {
        GrayPolicy policy = new GrayPolicy(GrayMode.ALLOWLIST, 0, Set.of("tenant-a"));

        assertThat(policy.isGray("tenant-a")).isTrue();
    }

    @Test
    void rejectsKeyOutsideAllowList() {
        GrayPolicy policy = new GrayPolicy(GrayMode.ALLOWLIST, 0, Set.of("tenant-a"));

        assertThat(policy.isGray("tenant-b")).isFalse();
    }

    @Test
    void returnsFalseForEveryKeyAtZeroPercentage() {
        GrayPolicy policy = new GrayPolicy(GrayMode.PERCENTAGE, 0, Set.of());

        assertThat(sampleKeys()).allSatisfy(key -> assertThat(policy.isGray(key)).isFalse());
    }

    @Test
    void returnsTrueForEveryKeyAtFullPercentage() {
        GrayPolicy policy = new GrayPolicy(GrayMode.PERCENTAGE, FULL_PERCENTAGE, Set.of());

        assertThat(sampleKeys()).allSatisfy(key -> assertThat(policy.isGray(key)).isTrue());
    }

    @Test
    void marksKeyWithSlotBelowPercentageThresholdAsGray() {
        GrayPolicy policy = new GrayPolicy(GrayMode.PERCENTAGE, THRESHOLD, Set.of());
        String key = findKeyWithSlot(slot -> slot < THRESHOLD);

        assertThat(slotOf(key)).isLessThan(THRESHOLD);
        assertThat(policy.isGray(key)).isTrue();
    }

    @Test
    void leavesKeyWithSlotAtOrAbovePercentageThresholdUntouched() {
        GrayPolicy policy = new GrayPolicy(GrayMode.PERCENTAGE, THRESHOLD, Set.of());
        String key = findKeyWithSlot(slot -> slot >= THRESHOLD);

        assertThat(slotOf(key)).isGreaterThanOrEqualTo(THRESHOLD);
        assertThat(policy.isGray(key)).isFalse();
    }

    @Test
    void returnsTheSameDecisionForTheSameKey() {
        GrayPolicy policy = new GrayPolicy(GrayMode.PERCENTAGE, THRESHOLD, Set.of());
        GrayPolicy rebuilt = new GrayPolicy(GrayMode.PERCENTAGE, THRESHOLD, Set.of());

        for (String key : sampleKeys()) {
            boolean decided = policy.isGray(key);
            assertThat(policy.isGray(key)).isEqualTo(decided);
            assertThat(rebuilt.isGray(key)).isEqualTo(decided);
            assertThat(decided).isEqualTo(slotOf(key) < THRESHOLD);
        }
    }

    @Test
    void rejectsNullKey() {
        GrayPolicy policy = new GrayPolicy(GrayMode.ALL, 0, Set.of());

        assertThatIllegalArgumentException()
                .isThrownBy(() -> policy.isGray(null))
                .withMessage("gray key must not be blank");
    }

    @Test
    void rejectsBlankKey() {
        GrayPolicy policy = new GrayPolicy(GrayMode.ALL, 0, Set.of());

        assertThatIllegalArgumentException()
                .isThrownBy(() -> policy.isGray(""))
                .withMessage("gray key must not be blank");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> policy.isGray(" "))
                .withMessage("gray key must not be blank");
    }

    @Test
    void rejectsNullMode() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new GrayPolicy(null, 0, Set.of()))
                .withMessage("brainid.gray.mode must not be null");
    }

    @Test
    void rejectsPercentageBelowZero() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new GrayPolicy(GrayMode.PERCENTAGE, -1, Set.of()))
                .withMessage("brainid.gray.percentage must be between 0 and 100: -1");
    }

    @Test
    void rejectsPercentageAboveHundred() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new GrayPolicy(GrayMode.PERCENTAGE, FULL_PERCENTAGE + 1, Set.of()))
                .withMessage("brainid.gray.percentage must be between 0 and 100: 101");
    }

    @Test
    void rejectsNullAllowList() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new GrayPolicy(GrayMode.ALLOWLIST, 0, null))
                .withMessage("brainid.gray.allowList must not be null");
    }

    @Test
    void rejectsBlankAllowListEntry() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new GrayPolicy(GrayMode.ALLOWLIST, 0, Set.of(" ")))
                .withMessage("brainid.gray.allowList must not contain blank entries");
    }

    @Test
    void rejectsNullAllowListEntry() {
        Set<String> allowList = new HashSet<>();
        allowList.add(null);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new GrayPolicy(GrayMode.ALLOWLIST, 0, allowList))
                .withMessage("brainid.gray.allowList must not contain blank entries");
    }

    @Test
    void copiesAllowListImmutably() {
        Set<String> allowList = new HashSet<>();
        allowList.add("tenant-a");
        GrayPolicy policy = new GrayPolicy(GrayMode.ALLOWLIST, 0, allowList);

        allowList.add("tenant-b");

        assertThat(policy.allowList()).containsExactly("tenant-a");
        assertThatThrownBy(() -> policy.allowList().add("tenant-c"))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    private static List<String> sampleKeys() {
        return IntStream.range(0, 10).mapToObj(index -> "gray-key-" + index).toList();
    }

    private static String findKeyWithSlot(IntPredicate condition) {
        return IntStream.range(0, 1000)
                .mapToObj(index -> "gray-key-" + index)
                .filter(key -> condition.test(slotOf(key)))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("no candidate key matches the slot condition"));
    }

    private static int slotOf(String key) {
        return Math.floorMod(key.hashCode(), FULL_PERCENTAGE);
    }
}