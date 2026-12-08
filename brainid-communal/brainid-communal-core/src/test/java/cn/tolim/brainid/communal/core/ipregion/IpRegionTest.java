package cn.tolim.brainid.communal.core.ipregion;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import org.junit.jupiter.api.Test;

class IpRegionTest {

    @Test
    void rejectsNullComponents() {
        assertThatNullPointerException().isThrownBy(() -> new IpRegion(null, "r", "p", "c", "i"));
        assertThatNullPointerException().isThrownBy(() -> new IpRegion("cn", null, "p", "c", "i"));
        assertThatNullPointerException().isThrownBy(() -> new IpRegion("cn", "r", null, "c", "i"));
        assertThatNullPointerException().isThrownBy(() -> new IpRegion("cn", "r", "p", null, "i"));
        assertThatNullPointerException().isThrownBy(() -> new IpRegion("cn", "r", "p", "c", null));
    }

    @Test
    void identifiesReservedRegions() {
        assertThat(new IpRegion("Reserved", "Reserved", "Reserved", "0", "0").isReserved()).isTrue();
        assertThat(new IpRegion("China", "Zhejiang", "Hangzhou", "0", "China").isReserved()).isFalse();
    }
}