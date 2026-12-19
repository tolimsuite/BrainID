package cn.tolim.brainid.openapi.endpoint;

import static cn.tolim.brainid.openapi.constant.OpenApiV1Constants.ORGANIZATION_PATH;

import cn.tolim.brainid.audit.annotation.Audit;
import cn.tolim.brainid.audit.event.type.EventType;
import cn.tolim.brainid.openapi.common.OpenApiResponse;
import cn.tolim.brainid.openapi.pojo.result.OrganizationChildResult;
import cn.tolim.brainid.openapi.pojo.result.OrganizationResult;
import cn.tolim.brainid.openapi.pojo.save.OrganizationCreateParam;
import cn.tolim.brainid.openapi.pojo.update.OrganizationUpdateParam;
import cn.tolim.brainid.openapi.service.OrganizationService;
import cn.tolim.brainid.support.lock.Lock;
import cn.tolim.brainid.support.repository.page.domain.Page;
import cn.tolim.brainid.support.repository.page.domain.PageModel;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@Validated
@Tag(name = "Organization")
@RestController
@RequiredArgsConstructor
@RequestMapping(value = ORGANIZATION_PATH, produces = MediaType.APPLICATION_JSON_VALUE)
public class OrganizationController {

  @Lock
  @PostMapping(value = "/create")
  @Audit(type = EventType.CREATE_ORG)
  @Operation(summary = "Create organization")
  public OpenApiResponse<Void> createOrganization(
      @RequestBody @Validated OrganizationCreateParam param) {
    organizationService.createOrg(param);
    return OpenApiResponse.success();
  }

  @Lock
  @Operation(summary = "Update organization")
  @Audit(type = EventType.UPDATE_ORG)
  @PutMapping(value = "/update")
  public OpenApiResponse<Void> updateOrganization(
      @RequestBody @Validated OrganizationUpdateParam param) {
    organizationService.updateOrg(param);
    return OpenApiResponse.success();
  }

  @Lock
  @Operation(summary = "Delete organization")
  @Audit(type = EventType.DELETE_ORG)
  @DeleteMapping(value = "/delete/{id}")
  public OpenApiResponse<Void> deleteOrganization(@PathVariable(value = "id") String id) {
    organizationService.deleteOrg(id);
    return OpenApiResponse.success();
  }

  @Lock
  @Operation(summary = "Enable organization")
  @PutMapping(value = "/enable/{id}")
  public OpenApiResponse<Void> enableOrganization(@PathVariable(value = "id") String id) {
    organizationService.updateStatus(id, Boolean.TRUE);
    return OpenApiResponse.success();
  }

  @Lock
  @Operation(summary = "Disable organization")
  @PutMapping(value = "/disable/{id}")
  public OpenApiResponse<Void> disableOrganization(@PathVariable(value = "id") String id) {
    organizationService.updateStatus(id, Boolean.FALSE);
    return OpenApiResponse.success();
  }

  @GetMapping(value = "/{parentId}/lst")
  @Operation(summary = "Get child organizations by parent ID")
  public OpenApiResponse<Page<OrganizationChildResult>> getChildOrganization(
      @PathVariable(value = "parentId") String parentId, @Valid PageModel page) {
    return OpenApiResponse.success(organizationService.getChildOrganization(parentId, page));
  }

  @Operation(summary = "Get organization by ID")
  @GetMapping(value = "/{id}")
  public OpenApiResponse<OrganizationResult> getOrganization(
      @PathVariable(value = "id") String id) {
    OrganizationResult result = organizationService.getOrganizationById(id);
    return OpenApiResponse.success(result);
  }

  @Operation(summary = "Get organization ID by external ID")
  @GetMapping(value = "/{externalId}/id")
  public OpenApiResponse<String> getOrganizationIdByExternalId(
      @PathVariable(value = "externalId") String externalId) {
    return OpenApiResponse.success(organizationService.getOrganizationIdByExternalId(externalId));
  }

  private final OrganizationService organizationService;
}
