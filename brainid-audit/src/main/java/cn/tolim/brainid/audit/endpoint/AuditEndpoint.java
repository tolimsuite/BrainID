package cn.tolim.brainid.audit.endpoint;

import static cn.tolim.brainid.support.constant.BrainIdConstants.API_PATH;

import cn.tolim.brainid.audit.endpoint.pojo.AuditListQuery;
import cn.tolim.brainid.audit.endpoint.pojo.AuditListResult;
import cn.tolim.brainid.audit.endpoint.pojo.DictResult;
import cn.tolim.brainid.audit.service.AuditService;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import cn.tolim.brainid.support.result.ApiRestResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import lombok.AllArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@Tag(name = "System audit")
@RestController
@RequestMapping(value = AuditEndpoint.AUDIT_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
@AllArgsConstructor
public class AuditEndpoint {

  public static final String AUDIT_PATH = API_PATH + "/audit";

  @Operation(description = "Query audit list")
  @GetMapping(value = "/list")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<Page<AuditListResult>> getAuditList(
      @Validated AuditListQuery query, PageModel pageModel) {
    Page<AuditListResult> list = auditService.getAuditList(query, pageModel);
    return ApiRestResult.ok(list);
  }

  @Validated
  @Operation(description = "Get audit types")
  @GetMapping(value = "/types/{user_type}")
  @PreAuthorize(
      value =
          "authenticated and"
              + " @sae.hasAuthority(T(cn.tolim.brainid.support.security.userdetails.UserType).ADMIN)")
  public ApiRestResult<List<DictResult>> getAuditDict(
      @PathVariable(name = "user_type")
          @NotNull(message = "{validation.audit.user_type.required}")
          String userType) {
    List<DictResult> dict = auditService.getAuditDict(userType);
    return ApiRestResult.ok(dict);
  }

  private final AuditService auditService;
}
