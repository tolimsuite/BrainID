package cn.tolim.brainid.synchronizer.dingtalk.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class DingTalkUserQueryTest {

    @Test
    void keepsQueryFields() {
        DingTalkUserQuery query = new DingTalkUserQuery(1, 0, 100, "zh_CN", "custom");

        assertThat(query.departmentId()).isEqualTo(1L);
        assertThat(query.cursor()).isZero();
        assertThat(query.size()).isEqualTo(100);
        assertThat(query.language()).isEqualTo("zh_CN");
        assertThat(query.orderField()).isEqualTo("custom");
    }

    @Test
    void rejectsNonPositiveDepartmentId() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new DingTalkUserQuery(0, 0, 100, "zh_CN", "custom"))
                .withMessage("departmentId must be positive but was 0");
    }

    @Test
    void rejectsNegativeCursor() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new DingTalkUserQuery(1, -1, 100, "zh_CN", "custom"))
                .withMessage("cursor must not be negative but was -1");
    }

    @Test
    void rejectsSizeBelowOne() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new DingTalkUserQuery(1, 0, 0, "zh_CN", "custom"))
                .withMessage("size must be between 1 and 100 but was 0");
    }

    @Test
    void rejectsSizeAboveHundred() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new DingTalkUserQuery(1, 0, 101, "zh_CN", "custom"))
                .withMessage("size must be between 1 and 100 but was 101");
    }

    @Test
    void rejectsBlankLanguage() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new DingTalkUserQuery(1, 0, 100, " ", "custom"))
                .withMessage("language must not be blank");
    }

    @Test
    void rejectsBlankOrderField() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new DingTalkUserQuery(1, 0, 100, "zh_CN", ""))
                .withMessage("orderField must not be blank");
    }
}