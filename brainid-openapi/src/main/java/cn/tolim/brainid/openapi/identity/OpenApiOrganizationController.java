package cn.tolim.brainid.openapi.identity;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import cn.tolim.brainid.communal.data.jpa.entity.JpaPageResults;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsService;
import cn.tolim.brainid.openapi.security.OpenApiPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.apache.commons.lang3.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "Open API 组织")
@RestController
@RequestMapping("/api/idm/Organizations")
public class OpenApiOrganizationController {

    private static final int MAX_PAGE_SIZE = 200;

    private final OrganizationsService organizationsService;

    public OpenApiOrganizationController(OrganizationsService organizationsService) {
        this.organizationsService = organizationsService;
    }

    @Operation(summary = "读取组织", operationId = "openApiOrganizationGet")
    @GetMapping("/{id}")
    public OrganizationView get(@PathVariable String id, HttpServletRequest request) {
        String instId = OpenApiPrincipal.require(request).instId();
        Organizations organization = organizationsService.get(id);
        if (organization == null || !instId.equals(organization.getInstId())) {
            throw new NotFoundException("ORGANIZATION_NOT_FOUND",
                    "Organization was not found: " + id);
        }
        return view(organization);
    }

    @Operation(summary = "查询组织", operationId = "openApiOrganizationSearch")
    @GetMapping
    public OrganizationPage search(@RequestParam(defaultValue = "1") int pageNumber,
                                   @RequestParam(defaultValue = "20") int pageSize,
                                   @RequestParam(required = false) String orgName,
                                   HttpServletRequest request) {
        String instId = OpenApiPrincipal.require(request).instId();
        int size = Math.min(Math.max(pageSize, 1), MAX_PAGE_SIZE);
        Organizations query = new Organizations();
        query.setInstId(instId);
        if (StringUtils.isNotBlank(orgName)) {
            query.setOrgName(orgName);
        }
        query.setPageNumber(pageNumber);
        query.setPageSize(size);
        JpaPageResults<Organizations> results = organizationsService.fetchPageResults(query);
        List<OrganizationView> rows = results.getRows() == null
                ? List.of()
                : results.getRows().stream()
                        .map(OpenApiOrganizationController::view)
                        .toList();
        return new OrganizationPage(
                rows, results.getPage(), results.getTotalPage(), results.getRecords());
    }

    private static OrganizationView view(Organizations organization) {
        return new OrganizationView(
                organization.getId(),
                organization.getOrgCode(),
                organization.getOrgName(),
                organization.getParentId(),
                organization.getCodePath(),
                organization.getStatus());
    }

    public record OrganizationView(
            String id,
            String orgCode,
            String orgName,
            String parentId,
            String codePath,
            int status) {
    }

    public record OrganizationPage(
            List<OrganizationView> rows,
            int page,
            int totalPage,
            long records) {
    }
}