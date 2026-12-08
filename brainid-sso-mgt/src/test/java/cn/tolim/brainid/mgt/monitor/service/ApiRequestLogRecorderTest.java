package cn.tolim.brainid.mgt.monitor.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import cn.tolim.brainid.communal.core.ipregion.IpRegionResolver;
import cn.tolim.brainid.communal.crypto.facade.CryptoFacade;
import cn.tolim.brainid.mgt.monitor.persistence.ApiRequestLogEntity;
import cn.tolim.brainid.mgt.monitor.persistence.ApiRequestLogMapper;
import cn.tolim.brainid.mgt.monitor.service.ApiRequestLogRecorder.ApiRequestRecord;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ApiRequestLogRecorderTest {

    private final ApiRequestLogMapper mapper = mock(ApiRequestLogMapper.class);
    private final CryptoFacade crypto = CryptoFacade.create();
    private final ApiRequestLogRecorder recorder = new ApiRequestLogRecorder(
            this.mapper,
            IpRegionResolver.fromClasspath(),
            this.crypto,
            Clock.fixed(Instant.parse("2026-12-08T10:00:00Z"), ZoneOffset.UTC));

    @AfterEach
    void closeCrypto() {
        this.crypto.close();
    }

    @Test
    void recordsTheProvinceAndMasksSensitiveBodiesForChineseAddresses() {
        this.recorder.record(new ApiRequestRecord(
                "POST",
                "/apis/brainid.tolim.cn/0.1.0-alpha.1/auth/sessions",
                200,
                42,
                "114.114.114.114",
                "{\"loginName\":\"admin\",\"password\":\"secret\",\"code\":\"123456\"}",
                "{\"code\":200,\"msg\":\"ok\",\"session\":{\"tokenValue\":\"abc\"}}",
                "session-token-value",
                "user-1",
                "admin-1"));

        ApiRequestLogEntity entity = inserted();
        assertThat(entity.getOccurredAt()).isEqualTo(Instant.parse("2026-12-08T10:00:00Z"));
        assertThat(entity.getMethod()).isEqualTo("POST");
        assertThat(entity.getPath()).isEqualTo("/apis/brainid.tolim.cn/0.1.0-alpha.1/auth/sessions");
        assertThat(entity.getStatus()).isEqualTo(200);
        assertThat(entity.getDurationMs()).isEqualTo(42);
        assertThat(entity.getClientIp()).isEqualTo("114.114.114.114");
        assertThat(entity.getCountry()).isEqualTo("中国");
        assertThat(entity.getProvince()).isEqualTo("江苏省");
        assertThat(entity.getCity()).isEqualTo("南京市");
        assertThat(entity.getIsp()).isNotBlank();
        assertThat(entity.getUserId()).isEqualTo("user-1");
        assertThat(entity.getAdminId()).isEqualTo("admin-1");
        assertThat(entity.getTokenFingerprint())
                .isEqualTo(this.crypto.digests().sha256Hex("session-token-value"))
                .isNotEqualTo("session-token-value");
        assertThat(entity.getRequestBody())
                .contains("\"password\":\"***\"")
                .contains("\"code\":\"***\"")
                .doesNotContain("secret")
                .doesNotContain("123456");
        assertThat(entity.getResponseBody())
                .contains("\"session\":\"***\"")
                .contains("\"code\":200")
                .doesNotContain("abc");
    }

    @Test
    void recordsOnlyTheCountryForOverseasAddresses() {
        this.recorder.record(new ApiRequestRecord(
                "GET", "/apis/x", 200, 10, "8.8.8.8", null, null, null, null, null));

        ApiRequestLogEntity entity = inserted();
        assertThat(entity.getCountry()).isEqualTo("United States");
        assertThat(entity.getProvince()).isNull();
        assertThat(entity.getCity()).isEqualTo("Mountain View");
        assertThat(entity.getIsp()).isEqualTo("Google LLC");
        assertThat(entity.getTokenFingerprint()).isNull();
    }

    @Test
    void skipsRegionForReservedAddresses() {
        this.recorder.record(new ApiRequestRecord(
                "GET", "/apis/x", 200, 10, "10.0.0.1", null, null, null, null, null));

        ApiRequestLogEntity entity = inserted();
        assertThat(entity.getCountry()).isNull();
        assertThat(entity.getProvince()).isNull();
        assertThat(entity.getCity()).isNull();
    }

    @Test
    void recordsWithoutRegionWhenTheAddressIsMissing() {
        this.recorder.record(new ApiRequestRecord(
                "GET", "/apis/x", 200, 10, null, null, null, null, null, null));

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