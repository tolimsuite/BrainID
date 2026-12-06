package cn.tolim.brainid.communal.identity.rest.organization;

import cn.tolim.brainid.communal.data.common.entity.Message;
import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsService;
import org.apache.commons.lang3.StringUtils;
import cn.tolim.brainid.communal.data.jpa.entity.JpaPageResults;
import io.swagger.v3.oas.annotations.Operation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

@RestController("identityOrganizationController")
@RequestMapping(value = {"/open/idm/Organization"})
public class OrganizationController {
    static final Logger _logger = LoggerFactory.getLogger(OrganizationController.class);

    @Autowired
    OrganizationsService organizationsService;

    @Operation(summary = "读取组织信息")
    @GetMapping(value = "/{id}")
    public Organizations getUser(@PathVariable String id) {
        _logger.debug("Organizations id {} ", id);
        return organizationsService.get(id);
    }

    @Operation(summary = "创建或更新组织")
    @PostMapping
    public Organizations create(@RequestBody Organizations org) {
        _logger.debug("Organizations content {} ", org);
        Organizations loadOrg = organizationsService.get(org.getId());
        if (loadOrg == null) {
            organizationsService.insert(org);
        } else {
            organizationsService.update(org);
        }
        return org;
    }

    @Operation(summary = "替换组织")
    @PutMapping(value = "/{id}")
    public Organizations replace(@PathVariable String id,
                                 @RequestBody Organizations org) {
        _logger.debug("Organizations id {} , content {} ", id, org);
        Organizations loadOrg = organizationsService.get(id);
        if (loadOrg == null) {
            organizationsService.insert(org);
        } else {
            organizationsService.update(org);
        }

        return org;
    }

    @Operation(summary = "删除组织")
    @DeleteMapping(value = "/{id}")
    @ResponseStatus(HttpStatus.OK)
    public void delete(@PathVariable final String id) {
        _logger.debug("Organizations id {} ", id);
        organizationsService.delete(id);

    }

    @Operation(summary = "分页搜索组织")
    @GetMapping(value = {"/.search"}, produces = {MediaType.APPLICATION_JSON_VALUE})
    public Message<JpaPageResults<Organizations>> search(@ModelAttribute Organizations org) {
        if (StringUtils.isBlank(org.getInstId())) {
            org.setInstId("1");
        }
        _logger.debug("Organizations {}", org);
        return new Message<>(organizationsService.fetchPageResults(org));
    }


}
