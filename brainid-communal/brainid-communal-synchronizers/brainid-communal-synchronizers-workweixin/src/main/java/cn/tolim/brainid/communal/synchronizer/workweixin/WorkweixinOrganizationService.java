package cn.tolim.brainid.communal.synchronizer.workweixin;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.http.HttpRequestAdapter;
import cn.tolim.brainid.communal.core.util.codec.JsonUtils;
import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import cn.tolim.brainid.communal.data.synchronizer.entity.SynchroAssociation;
import cn.tolim.brainid.communal.data.synchronizer.entity.SynchroRelated;
import cn.tolim.brainid.communal.synchronizer.core.contract.AbstractSynchronizerService;
import cn.tolim.brainid.communal.synchronizer.core.contract.ISynchronizerService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.ObjectUtils;

import java.lang.reflect.InvocationTargetException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static cn.tolim.brainid.communal.synchronizer.core.support.FieldUtil.*;

@Service
public class WorkweixinOrganizationService extends AbstractSynchronizerService implements ISynchronizerService {
    static final Logger _logger = LoggerFactory.getLogger(WorkweixinOrganizationService.class);
    private static final Integer ORG_TYPE = 2;
    public static final String DEFAULT_BASE_URL = "https://qyapi.weixin.qq.com";
    private static final String DEPTS_PATH = "/cgi-bin/department/list?access_token=%s";
    static long ROOT_DEPT_ID = 1;
    String baseUrl = DEFAULT_BASE_URL;
    String access_token;

    public WorkweixinOrganizationService() {
    }

    public WorkweixinOrganizationService(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    @Override
    public void sync() {
        _logger.info("Sync Workweixin Organizations ...");

        try {
            WorkWeixinDeptsResponse rsp = requestDepartmentList(access_token);

            // Reorder departments so parents are processed before their children.
            List<WorkWeixinDepts> deptWxListAfterLevelSort = sortDepartments(rsp.getDepartment());

            // Critical fields must not depend on mappings because invalid mappings break synchronization.
            Map<String, String> fieldMap = getFieldMap(Long.parseLong(synchronizer.getId()));
            String targetIdField = getLocalFieldMappingByWx(fieldMap, "id");

            for (WorkWeixinDepts deptWxCur : deptWxListAfterLevelSort) {
                _logger.debug("sync workweixin dept : {} {} {}", deptWxCur.getId(), deptWxCur.getName(), deptWxCur.getParentid());
                if (deptWxCur.getId() == ROOT_DEPT_ID) {
                    Organizations rootOrganization = organizationsService.get(Organizations.ROOT_ORG_ID);
                    if (rootOrganization == null) {
                        _logger.error("根组织不存在(ID: {}), 无法同步企业微信根部门", Organizations.ROOT_ORG_ID);
                        throw new RuntimeException("根组织不存在, 同步失败! 请先确保系统中存在根组织(ID: " + Organizations.ROOT_ORG_ID + ")");
                    }
                    SynchroRelated rootSynchroRelated = buildSynchroRelated(rootOrganization, deptWxCur);
                    synchroRelatedService.updateSynchroRelated(
                            this.synchronizer, rootSynchroRelated, Organizations.CLASS_TYPE);
                    rootOrganization.setOrgName(deptWxCur.getName());
                    organizationsService.update(rootOrganization);
                } else {
                    SynchroRelated synchroRelated =
                            synchroRelatedService.findByOriginId(
                                    this.synchronizer, deptWxCur.getId() + "", Organizations.CLASS_TYPE);
                    SynchroRelated synchroRelatedParent =
                            synchroRelatedService.findByOriginId(
                                    this.synchronizer, deptWxCur.getParentid() + "", Organizations.CLASS_TYPE);

                    Organizations orgCurrent = buildOrgByFiledMap(deptWxCur, synchroRelatedParent, fieldMap);
                    String deptWxParentId = String.valueOf(deptWxCur.getParentid());

                    Organizations parentOrg = findOrganizationByField(targetIdField, deptWxParentId);
                    if (parentOrg == null) {
                        throw new RuntimeException("无法找到上级组织, 同步失败! 企业微信父部门Id: " + deptWxParentId);
                    }

                    orgCurrent.setParentId(parentOrg.getId());
                    orgCurrent.setParentCode(parentOrg.getOrgCode());
                    orgCurrent.setParentName(parentOrg.getOrgName());

                    if (ObjectUtils.isEmpty(orgCurrent.getFullName())) {
                        orgCurrent.setFullName(orgCurrent.getOrgName());
                    }

                    if (synchroRelated == null) {
                        orgCurrent.setId(orgCurrent.generateId());
                        organizationsService.insert(orgCurrent);
                        _logger.debug("Organizations : " + orgCurrent);

                        synchroRelated = buildSynchroRelated(orgCurrent, deptWxCur);
                    } else {
                        Organizations currentOrg = findOrganizationByField(targetIdField, String.valueOf(deptWxCur.getId()));
                        if (currentOrg == null) {
                            orgCurrent.setId(synchroRelated.getObjectId());
                            organizationsService.insert(orgCurrent);
                        } else {
                            orgCurrent.setId(synchroRelated.getObjectId());
                            organizationsService.update(orgCurrent);
                        }
                    }

                    synchroRelatedService.updateSynchroRelated(
                            this.synchronizer, synchroRelated, Organizations.CLASS_TYPE);
                }
            }

        } catch (Exception e) {
            _logger.error("同步企业微信组织失败", e);
            throw new RuntimeException("同步企业微信组织失败: " + e.getMessage(), e);
        }

    }

    public SynchroRelated buildSynchroRelated(Organizations organization, WorkWeixinDepts dept) {
        return new SynchroRelated(
                organization.getId(),
                organization.getOrgName(),
                organization.getOrgName(),
                Organizations.CLASS_TYPE,
                synchronizer.getId(),
                synchronizer.getName(),
                dept.getId() + "",
                dept.getName(),
                "",
                dept.getParentid() + "",
                synchronizer.getInstId());
    }

    public WorkWeixinDeptsResponse requestDepartmentList(String access_token) {
        HttpRequestAdapter request = new HttpRequestAdapter();
        String responseBody = request.get(String.format(baseUrl + DEPTS_PATH, access_token));
        WorkWeixinDeptsResponse deptsResponse = JsonUtils.stringToObject(responseBody, WorkWeixinDeptsResponse.class);

        _logger.trace("response : " + responseBody);
        if (deptsResponse == null) {
            throw new IllegalStateException("Failed to parse Workweixin department response");
        }
        if (deptsResponse.getDepartment() != null) {
            for (WorkWeixinDepts dept : deptsResponse.getDepartment()) {
                _logger.debug("WorkWeixinDepts : " + dept);
            }
        }
        return deptsResponse;
    }

    public Organizations buildOrganization(WorkWeixinDepts dept, SynchroRelated synchroRelatedParent) {

        Organizations org = new Organizations();
        org.setOrgName(dept.getName());
        org.setOrgCode(dept.getId() + "");
        org.setParentId(synchroRelatedParent.getObjectId());
        org.setParentName(synchroRelatedParent.getObjectName());
        org.setSortIndex(dept.getOrder());
        org.setInstId(this.synchronizer.getInstId());
        org.setStatus(ConstsStatus.ACTIVE);
        org.setDescription("WorkWeixin");
        return org;
    }

    public String getLocalFieldMappingByWx(Map<String, String> fieldMap, String expectField) {
        for (Map.Entry<String, String> entry : fieldMap.entrySet()) {
            String orgProperty = entry.getKey();
            String sourceProperty = entry.getValue();
            if (sourceProperty.equals(expectField)) {
                return orgProperty;
            }
        }
        throw new RuntimeException(String.format(
                "未找到企业微信字段'%s'映射后的本地字段，请检查同步器(ID: %s)的字段映射配置",
                expectField, this.synchronizer.getId()));
    }

    public Organizations buildOrgByFiledMap(WorkWeixinDepts dept, SynchroRelated synchroRelatedParent, Map<String, String> fieldMap) {
        Organizations org = new Organizations();

        for (Map.Entry<String, String> entry : fieldMap.entrySet()) {
            String orgProperty = entry.getKey();
            String sourceProperty = entry.getValue();
            try {
                Object sourceValue = null;

                if (hasField(dept.getClass(), sourceProperty)) {
                    sourceValue = getFieldValue(dept, sourceProperty);
                } else if (synchroRelatedParent != null && hasField(SynchroRelated.class, sourceProperty)) {
                    sourceValue = getFieldValue(synchroRelatedParent, sourceProperty);
                }
                if (sourceValue != null) {
                    setFieldValue(org, orgProperty, sourceValue);
                }
            } catch (NoSuchMethodException | InvocationTargetException | IllegalAccessException e) {
                _logger.error("Failed to map organization field '{}' from '{}'", orgProperty, sourceProperty, e);
                throw new IllegalStateException(
                        "Failed to map organization field '" + orgProperty + "' from '" + sourceProperty + "'", e);
            }
        }
        org.setInstId(this.synchronizer.getInstId());
        org.setStatus(ConstsStatus.ACTIVE);
        org.setDescription("WorkWeixin");
        org.setType("department");
        return org;

    }

    public Map<String, String> getFieldMap(Long jobId) {
        Map<String, String> filedMap = new HashMap<>();
        List<SynchroAssociation> syncJobConfigFieldList = synchroAssociationService.findBySyncId(jobId);
        for (SynchroAssociation element : syncJobConfigFieldList) {
            if (Integer.parseInt(element.getObjectType()) == ORG_TYPE) {
                filedMap.put(element.getTargetField(), element.getSourceField());
            }
        }
        return filedMap;
    }

    private void validateFieldName(String fieldName) {
        if (fieldName == null || fieldName.trim().isEmpty()) {
            throw new IllegalArgumentException("字段名不能为空");
        }
        if (!fieldName.matches("^[a-zA-Z_][a-zA-Z0-9_]*$")) {
            throw new IllegalArgumentException("非法的字段名: " + fieldName + ", 字段名只能包含字母、数字和下划线，且必须以字母或下划线开头");
        }
    }

    private Organizations findOrganizationByField(String fieldName, String fieldValue) {
        // Validate dynamic field names before using them in SQL.
        validateFieldName(fieldName);

        return organizationsService.findOne(
                fieldName + " = ? AND instId = ?",
                new Object[]{fieldValue, this.synchronizer.getInstId()},
                new int[]{Types.VARCHAR, Types.VARCHAR}
        );
    }

    private List<WorkWeixinDepts> sortDepartments(List<WorkWeixinDepts> departments) {
        if (departments == null || departments.isEmpty()) {
            return departments;
        }

        Map<Long, WorkWeixinDepts> deptMap = new HashMap<>();
        Map<Long, List<WorkWeixinDepts>> parentToChildrenMap = new HashMap<>();

        for (WorkWeixinDepts dept : departments) {
            deptMap.put(dept.getId(), dept);
            parentToChildrenMap.computeIfAbsent(dept.getParentid(), k -> new ArrayList<>()).add(dept);
        }

        List<WorkWeixinDepts> sortedList = new ArrayList<>();

        List<Long> queue = new ArrayList<>();

        for (WorkWeixinDepts dept : departments) {
            if (!deptMap.containsKey(dept.getParentid())) {
                queue.add(dept.getId());
            }
        }

        while (!queue.isEmpty()) {
            Long currentId = queue.remove(0);
            WorkWeixinDepts currentDept = deptMap.get(currentId);

            if (currentDept != null) {
                sortedList.add(currentDept);

                List<WorkWeixinDepts> children = parentToChildrenMap.get(currentId);
                if (children != null) {
                    for (WorkWeixinDepts child : children) {
                        queue.add(child.getId());
                    }
                }
            }
        }

        return sortedList;
    }

    public String getAccess_token() {
        return access_token;
    }

    public void setAccess_token(String access_token) {
        this.access_token = access_token;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

}
