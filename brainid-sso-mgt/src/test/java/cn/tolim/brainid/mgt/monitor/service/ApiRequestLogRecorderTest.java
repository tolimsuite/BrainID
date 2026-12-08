package cn.tolim.brainid.mgt.monitor.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import cn.tolim.brainid.communal.core.ipregion.IpRegionResolver;
import cn.tolim.brainid.mgt.monitor.persistence.ApiRequestLogEntity;
import cn.tolim.brainid.mgt.monitor.persistence.ApiRequestLogMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ApiRequestLogRecorderTest {

    private final ApiRequestLogMapper mapper = mock(ApiRequestLogMapper.class);
    private final ApiRequestLogRecorder recorder = new ApiRequestLogRecorder(
            this.mapper,
            IpRegionResolver.fromClasspath(),
            Clock.fixed(Instant.parse("2026-12-08T10:00:00Z"), ZoneOffset.UTC));

    @Test
    void recordsTheProvinceForChineseAddresses() {
        this.recorder.record("GET", "/apis/brainid.tolim.cn/0.1.0-alpha.1/mgt/dashboard/overview", 200, 42,
                "114.114.114.114");

        ApiRequestLogEntity entity = inserted();
        assertThat(entity.getOccurredAt()).isEqualTo(Instant.parse("2026-12-08T10:00:00Z"));
        assertThat(entity.getMethod()).isEqualTo("GET");
        assertThat(entity.getPath()).isEqualTo("/apis/brainid.tolim.cn/0.1.0-alpha.1/mgt/dashboard/overview");
        assertThat(entity.getStatus()).isEqualTo(200);
        assertThat(entity.getDurationMs()).isEqualTo(42);
        assertThat(entity.getClientIp()).isEqualTo("114.114.114.114");
        assertThat(entity.getCountry()).isEqualTo("中国");
        assertThat(entity.getProvince()).isEqualTo("江苏省");
    }

    @Test
    void recordsOnlyTheCountryForOverseasAddresses() {
        this.recorder.record("GET", "/apis/x", 200, 10, "8.8.8.8");

        ApiRequestLogEntity entity = inserted();
        assertThat(entity.getCountry()).isEqualTo("United States");
        assertThat(entity.getProvince()).isNull();
    }

    @Test
    void skipsRegionForReservedAddresses() {
        this.recorder.record("GET", "/apis/x", 200, 10, "10.0.0.1");

        ApiRequestLogEntity entity = inserted();
        assertThat(entity.getCountry()).isNull();
        assertThat(entity.getProvince()).isNull();
    }

    @Test
    void recordsWithoutRegionWhenTheAddressIsMissing() {
        this.recorder.record("GET", "/apis/x", 200, 10, null);

        ApiRequestLogEntity entity = inserted();
        assertThat(entity.getCountry()).isNull();
        assertThat(entity.getProvince()).isNull();
    }

    private ApiRequestLogEntity inserted() {
        ArgumentCaptor<ApiRequestLogEntity> captor =
                ArgumentCaptor.forClass(ApiRequestLogEntity.class);
        verify(this.mapper).insert(captor.capture());
        return captor.getValue();
    }
}