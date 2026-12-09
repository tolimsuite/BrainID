package cn.tolim.brainid.audit.constant;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class AuditIndexTest {

  @Test
  void buildsDailyIndexFromDate() {
    assertThat(AuditIndex.dailyIndex(LocalDate.of(2026, 12, 9)))
        .isEqualTo("brainid-audit-2026.12.09");
    assertThat(AuditIndex.SEARCH_PATTERN).isEqualTo("brainid-audit-*");
  }
}