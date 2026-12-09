package cn.tolim.brainid.mgt.converter.account;

import static org.assertj.core.api.Assertions.assertThat;

import cn.tolim.brainid.audit.document.AuditDocument;
import cn.tolim.brainid.audit.document.AuditEventDocument;
import cn.tolim.brainid.audit.document.AuditGeoLocationDocument;
import cn.tolim.brainid.audit.document.AuditUserAgentDocument;
import cn.tolim.brainid.audit.enums.EventStatus;
import cn.tolim.brainid.audit.enums.TargetType;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.mgt.pojo.result.account.UserLoginAuditListResult;
import cn.tolim.brainid.support.repository.page.domain.Page;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class UserConverterAuditTest {

  @Test
  void convertsPortalLoginDocument() {
    AuditDocument document =
        AuditDocument.builder()
            .id("audit-1")
            .event(
                AuditEventDocument.builder()
                    .type(EventType.LOGIN_PORTAL.getCode())
                    .time(Instant.parse("2026-12-09T06:30:15Z"))
                    .status(EventStatus.SUCCESS.getCode())
                    .build())
            .userAgent(
                AuditUserAgentDocument.builder()
                    .browser("Chrome")
                    .platform("macOS")
                    .platformVersion("15")
                    .build())
            .geoLocation(
                AuditGeoLocationDocument.builder().ip("10.0.0.1").cityName("Beijing").build())
            .build();
    Page<AuditDocument> page = new Page<>();
    page.setList(List.of(document));
    page.setPagination(Page.Pagination.builder().total(1L).totalPages(1).current(1).build());

    UserLoginAuditListResult result =
        new UserConverter().documentConvertToAuditListResult(page).getList().getFirst();

    assertThat(result.getId()).isEqualTo("audit-1");
    assertThat(result.getAppName()).isEqualTo(TargetType.PORTAL.getDesc());
    assertThat(result.getClientIp()).isEqualTo("10.0.0.1");
    assertThat(result.getLocation()).isEqualTo("Beijing");
    assertThat(result.getBrowser()).isEqualTo("Chrome");
    assertThat(result.getPlatform()).isEqualTo("macOS 15");
    assertThat(result.getEventStatus()).isEqualTo(EventStatus.SUCCESS);
  }
}
