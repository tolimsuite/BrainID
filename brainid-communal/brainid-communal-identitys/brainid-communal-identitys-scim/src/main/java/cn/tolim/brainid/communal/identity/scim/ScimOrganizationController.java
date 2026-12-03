package cn.tolim.brainid.communal.identity.scim;

import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsService;
import cn.tolim.brainid.communal.identity.scim.resources.ScimMeta;
import cn.tolim.brainid.communal.identity.scim.resources.ScimOrganization;
import cn.tolim.brainid.communal.identity.scim.resources.ScimParameters;
import cn.tolim.brainid.communal.identity.scim.resources.ScimSearchResult;
import org.apache.commons.lang3.StringUtils;
import cn.tolim.brainid.communal.data.jpa.entity.JpaPageResults;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping(value = "/api/idm/SCIM/v2/Organizations")
public class ScimOrganizationController {
    static final Logger _logger = LoggerFactory.getLogger(ScimOrganizationController.class);

    @Autowired
    OrganizationsService organizationsService;

    @GetMapping(value = "/{id}")
    public ScimOrganization get(@PathVariable String id,
                                @RequestParam(required = false) String attributes) {
        _logger.debug("ScimOrganization id {} , attributes {}", id, attributes);
        Organizations org = organizationsService.get(id);
        ScimOrganization scimOrg = org2ScimOrg(org);

        return scimOrg;
    }

    @PostMapping
    public ScimOrganization create(@RequestBody ScimOrganization scimOrg,
                                   @RequestParam(required = false) String attributes,
                                   UriComponentsBuilder builder) throws IOException {
        _logger.debug("ScimOrganization content {} , attributes {}", scimOrg, attributes);
        Organizations createOrg = scimOrg2Org(scimOrg);
        organizationsService.insert(createOrg);
        return get(createOrg.getId(), attributes);
    }

    @PutMapping(value = "/{id}")
    public ScimOrganization replace(@PathVariable String id,
                                    @RequestBody ScimOrganization scimOrg,
                                    @RequestParam(required = false) String attributes) throws IOException {
        _logger.debug("ScimOrganization content {} , attributes {}", scimOrg, attributes);
        Organizations updateOrg = scimOrg2Org(scimOrg);
        organizationsService.update(updateOrg);
        return get(id, attributes);
    }

    @DeleteMapping(value = "/{id}")
    @ResponseStatus(HttpStatus.OK)
    public void delete(@PathVariable final String id) {
        _logger.debug("ScimOrganization id {}", id);
        organizationsService.delete(id);
    }

    @GetMapping
    public ScimSearchResult<ScimOrganization> searchWithGet(@ModelAttribute ScimParameters requestParameters) {
        return searchWithPost(requestParameters);
    }

    @PostMapping(value = "/.search")
    public ScimSearchResult<ScimOrganization> searchWithPost(@ModelAttribute ScimParameters requestParameters) {
        requestParameters.parse();
        _logger.debug("requestParameters {} ", requestParameters);
        Organizations queryModel = new Organizations();
        queryModel.setPageSize(requestParameters.getCount());
        queryModel.calculate(requestParameters.getStartIndex());

        JpaPageResults<Organizations> orgResults = organizationsService.fetchPageResults(queryModel);
        List<ScimOrganization> resultList = new ArrayList<ScimOrganization>();
        for (Organizations org : orgResults.getRows()) {
            resultList.add(org2ScimOrg(org));
        }
        ScimSearchResult<ScimOrganization> scimSearchResult =
                new ScimSearchResult<ScimOrganization>(
                        resultList,
                        orgResults.getRecords(),
                        queryModel.getPageSize(),
                        requestParameters.getStartIndex());

        return scimSearchResult;
    }

    public ScimOrganization org2ScimOrg(Organizations org) {
        ScimOrganization scimOrg = new ScimOrganization();
        scimOrg.setId(org.getId());
        scimOrg.setCode(org.getOrgCode());
        scimOrg.setName(org.getOrgName());
        scimOrg.setDisplayName(org.getOrgName());
        scimOrg.setFullName(org.getFullName());
        scimOrg.setType(org.getType());
        scimOrg.setLevel(org.getLevel());
        scimOrg.setDivision(org.getDivision());
        scimOrg.setSortOrder(org.getSortOrder());
        scimOrg.setCodePath(org.getCodePath());
        scimOrg.setNamePath(org.getNamePath());
        scimOrg.setDescription(org.getDescription());

        scimOrg.setParentId(org.getParentId());
        scimOrg.setParent(org.getParentId());
        scimOrg.setParentName(org.getParentName());

        scimOrg.setParentName(org.getParentName());
        if (StringUtils.isNotBlank(org.getSortOrder())) {
            scimOrg.setOrder(Long.parseLong(org.getSortOrder()));
        } else {
            scimOrg.setOrder(1);
        }
        scimOrg.setExternalId(org.getId());

        ScimMeta meta = new ScimMeta("Organization");

        if (org.getCreatedDate() != null) {
            meta.setCreated(org.getCreatedDate());
        }
        if (org.getModifiedDate() != null) {
            meta.setLastModified(org.getModifiedDate());
        }
        scimOrg.setMeta(meta);
        return scimOrg;
    }

    public Organizations scimOrg2Org(ScimOrganization scimOrg) {
        Organizations org = new Organizations();
        org.setId(scimOrg.getId());
        org.setOrgCode(scimOrg.getCode());
        org.setFullName(scimOrg.getFullName());
        org.setOrgName(StringUtils.isNotBlank(scimOrg.getName()) ? scimOrg.getName() : scimOrg.getDisplayName());
        org.setParentId(StringUtils.isNotBlank(scimOrg.getParentId()) ? scimOrg.getParentId() : scimOrg.getParent());
        org.setParentCode(scimOrg.getParentCode());
        org.setParentName(scimOrg.getParentName());
        org.setSortOrder(StringUtils.isNotBlank(scimOrg.getSortOrder()) ? scimOrg.getSortOrder() : scimOrg.getOrder() + "");
        org.setLevel(scimOrg.getLevel());
        org.setType(scimOrg.getType());
        org.setDivision(scimOrg.getDivision());
        org.setDescription(scimOrg.getDescription());
        return org;
    }
}
