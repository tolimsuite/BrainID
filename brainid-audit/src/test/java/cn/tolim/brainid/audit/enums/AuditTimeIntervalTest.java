package cn.tolim.brainid.audit.enums;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class AuditTimeIntervalTest {

  @Test
  void formatsBucketLabelsForEachInterval() {
    long epochMillis =
        LocalDateTime.of(2026, 12, 9, 14, 5).atZone(ZoneId.systemDefault()).toInstant()
            .toEpochMilli();

    assertThat(AuditTimeInterval.HOUR.format(epochMillis)).isEqualTo("14:00");
    assertThat(AuditTimeInterval.DAY.format(epochMillis)).isEqualTo("09");
    assertThat(AuditTimeInterval.MONTH.format(epochMillis)).isEqualTo("12");
  }
}