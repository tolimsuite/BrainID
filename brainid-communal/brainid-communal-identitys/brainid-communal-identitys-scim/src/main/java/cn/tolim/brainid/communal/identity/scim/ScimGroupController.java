package cn.tolim.brainid.communal.identity.scim;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.idm.entity.Groups;
import jakarta.servlet.http.HttpServletRequest;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.GroupMemberService;
import cn.tolim.brainid.communal.data.idm.service.GroupsService;
import cn.tolim.brainid.communal.identity.scim.resources.*;
import cn.tolim.brainid.communal.data.jpa.entity.JpaPageResults;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@RestController
@RequestMapping(value = "/api/idm/SCIM/v2/Groups")
public class ScimGroupController {
    static final Logger _logger = LoggerFactory.getLogger(ScimGroupController.class);

    @Autowired
    GroupsService groupsService;

    @Autowired
    GroupMemberService groupMemberService;

    @GetMapping(value = "/{id}")
    public ScimGroup get(@PathVariable String id,
                         @RequestParam(required = false) String attributes,
                         HttpServletRequest request) {
        _logger.debug("ScimGroup id {} , attributes {}", id, attributes);
        Groups group = groupsService.get(id);
        if (group == null || !OpenApiTenant.require(request).equals(group.getInstId())) {
            throw new NotFoundException("SCIM_GROUP_NOT_FOUND", "Group was not found: " + id);
        }
        ScimGroup scimGroup = group2ScimGroup(group);
        List<UserInfo> userList = groupMemberService.queryMemberByGroupId(id);
        if (userList != null && userList.size() > 0) {
            Set<ScimMemberRef> members = new HashSet<ScimMemberRef>();
            for (UserInfo user : userList) {
                members.add(new ScimMemberRef(user.getDisplayName(), user.getId()));
            }
            scimGroup.setMembers(members);
        }
        return scimGroup;
    }

    @PostMapping
    public ScimGroup create(@RequestBody ScimGroup scimGroup,
                            @RequestParam(required = false) String attributes,
                            HttpServletRequest request,
                            UriComponentsBuilder builder) throws IOException {
        _logger.debug("ScimGroup content {} , attributes {}", scimGroup, attributes);
        Groups group = scimGroup2Role(scimGroup);
        group.setInstId(OpenApiTenant.require(request));
        groupsService.insert(group);
        return get(group.getId(), attributes, request);
    }

    @PutMapping(value = "/{id}")
    public ScimGroup replace(@PathVariable String id,
                             @RequestBody ScimGroup scimGroup,
                             @RequestParam(required = false) String attributes,
                             HttpServletRequest request)
            throws IOException {
        _logger.debug("ScimGroup content {} , attributes {}", scimGroup, attributes);
        Groups existing = groupsService.get(id);
        if (existing == null || !OpenApiTenant.require(request).equals(existing.getInstId())) {
            throw new NotFoundException("SCIM_GROUP_NOT_FOUND", "Group was not found: " + id);
        }
        Groups group = scimGroup2Role(scimGroup);
        group.setId(id);
        group.setInstId(existing.getInstId());
        groupsService.update(group);
        return get(id, attributes, request);
    }

    @DeleteMapping(value = "/{id}")
    @ResponseStatus(HttpStatus.OK)
    public void delete(@PathVariable final String id, HttpServletRequest request) {
        _logger.debug("ScimGroup id {} ", id);
        Groups existing = groupsService.get(id);
        if (existing == null || !OpenApiTenant.require(request).equals(existing.getInstId())) {
            throw new NotFoundException("SCIM_GROUP_NOT_FOUND", "Group was not found: " + id);
        }
        groupsService.delete(id);
    }

    @GetMapping
    public ScimSearchResult<ScimGroup> searchWithGet(@ModelAttribute ScimParameters requestParameters,
                                                     HttpServletRequest request) {
        return searchWithPost(requestParameters, request);
    }

    @PostMapping(value = "/.search")
    public ScimSearchResult<ScimGroup> searchWithPost(@ModelAttribute ScimParameters requestParameters,
                                                      HttpServletRequest request) {
        requestParameters.parse();
        _logger.debug("requestParameters {} ", requestParameters);
        Groups queryModel = new Groups();
        queryModel.setInstId(OpenApiTenant.require(request));
        queryModel.setPageSize(requestParameters.getCount());
        queryModel.calculate(requestParameters.getStartIndex());

        JpaPageResults<Groups> orgResults = groupsService.fetchPageResults(queryModel);
        List<ScimGroup> resultList = new ArrayList<ScimGroup>();
        for (Groups group : orgResults.getRows()) {
            resultList.add(group2ScimGroup(group));
        }
        ScimSearchResult<ScimGroup> scimSearchResult =
                new ScimSearchResult<ScimGroup>(
                        resultList,
                        orgResults.getRecords(),
                        queryModel.getPageSize(),
                        requestParameters.getStartIndex());
        return scimSearchResult;
    }

    public ScimGroup group2ScimGroup(Groups group) {
        ScimGroup scimGroup = new ScimGroup();
        scimGroup.setId(group.getId());
        scimGroup.setExternalId(group.getId());
        scimGroup.setDisplayName(group.getGroupName());

        ScimMeta meta = new ScimMeta("Group");
        if (group.getCreatedDate() != null) {
            meta.setCreated(group.getCreatedDate());
        }
        if (group.getModifiedDate() != null) {
            meta.setLastModified(group.getModifiedDate());
        }
        scimGroup.setMeta(meta);

        return scimGroup;
    }

    public Groups scimGroup2Role(ScimGroup scimGroup) {
        Groups group = new Groups();
        group.setId(scimGroup.getId());
        group.setGroupName(scimGroup.getDisplayName());
        return group;
    }
}
