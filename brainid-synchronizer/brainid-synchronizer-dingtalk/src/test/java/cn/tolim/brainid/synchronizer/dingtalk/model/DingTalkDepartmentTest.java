package cn.tolim.brainid.synchronizer.dingtalk.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import org.junit.jupiter.api.Test;

class DingTalkDepartmentTest {

    @Test
    void keepsPositiveDepartmentId() {
        assertThat(new DingTalkDepartment(5).departmentId()).isEqualTo(5L);
    }

    @Test
    void rejectsNonPositiveDepartmentId() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new DingTalkDepartment(0))
                .withMessage("departmentId must be positive but was 0");
    }
}