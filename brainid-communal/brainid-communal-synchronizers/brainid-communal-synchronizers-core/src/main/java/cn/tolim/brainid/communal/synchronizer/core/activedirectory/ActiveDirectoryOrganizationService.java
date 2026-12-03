package cn.tolim.brainid.communal.synchronizer.core.activedirectory;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.data.history.entity.HistorySynchronizer;
import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import cn.tolim.brainid.communal.data.synchronizer.entity.SynchroAssociation;
import cn.tolim.brainid.communal.data.synchronizer.entity.SynchroRelated;
import cn.tolim.brainid.communal.synchronizer.core.contract.AbstractSynchronizerService;
import cn.tolim.brainid.communal.synchronizer.core.contract.ISynchronizerService;
import cn.tolim.brainid.communal.synchronizer.core.ldap.LdapUtils;
import cn.tolim.brainid.communal.synchronizer.core.ldap.activedirectory.ActiveDirectoryUtils;
import cn.tolim.brainid.communal.synchronizer.core.ldap.constant.OrganizationalUnit;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import javax.naming.NamingEnumeration;
import javax.naming.NamingException;
import javax.naming.directory.Attribute;
import javax.naming.directory.SearchResult;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static cn.tolim.brainid.communal.synchronizer.core.support.FieldUtil.getFieldValue;
import static cn.tolim.brainid.communal.synchronizer.core.support.FieldUtil.setFieldValue;

@Service
public class ActiveDirectoryOrganizationService extends AbstractSynchronizerService implements ISynchronizerService {
    static final Logger _logger = LoggerFactory.getLogger(ActiveDirectoryOrganizationService.class);

    private static final Integer ORG_TYPE = 2;
    ActiveDirectoryUtils ldapUtils;

    @Override
    public void sync() {
        loadOrgsByInstId(this.synchronizer.getInstId(), Organizations.ROOT_ORG_ID);
        _logger.info("Sync ActiveDirectory Organizations ...");
        try {
            ArrayList<Organizations> orgsList = queryActiveDirectory();
            int maxLevel = 0;
            for (Organizations organization : orgsList) {
                maxLevel = (maxLevel < organization.getLevel()) ? organization.getLevel() : maxLevel;
            }

            for (int level = 2; level <= maxLevel; level++) {
                for (Organizations organization : orgsList) {
                    if (organization.getLevel() == level) {
                        String parentNamePath = organization.getNamePath().substring(0, organization.getNamePath().lastIndexOf("/"));

                        if (orgsNamePathMap.get(organization.getNamePath()) != null) {
                            _logger.info("org  {} exists.", orgsNamePathMap.get(organization.getNamePath()).getNamePath());
                            continue;
                        }

                        Organizations parentOrg = orgsNamePathMap.get(parentNamePath);
                        if (parentOrg == null) {
                            parentOrg = rootOrganization;
                        }
                        organization.setParentId(parentOrg.getId());
                        organization.setParentName(parentOrg.getOrgName());
                        organization.setCodePath(parentOrg.getCodePath() + "/" + organization.getId());
                        _logger.info("parentNamePath {} , namePah {}", parentNamePath, organization.getNamePath());

                        SynchroRelated synchroRelated =
                                synchroRelatedService.findByOriginId(
                                        this.synchronizer, organization.getLdapDn(), Organizations.CLASS_TYPE);
                        if (synchroRelated == null) {
                            organization.setId(organization.generateId());
                            organizationsService.insert(organization);
                            _logger.debug("Organizations : {}", organization);

                            synchroRelated = buildSynchroRelated(organization, organization.getLdapDn(), organization.getOrgName());
                        } else {
                            organization.setId(synchroRelated.getObjectId());
                            organizationsService.update(organization);
                        }

                        synchroRelatedService.updateSynchroRelated(
                                this.synchronizer, synchroRelated, Organizations.CLASS_TYPE);

                        orgsNamePathMap.put(organization.getNamePath(), organization);

                        HistorySynchronizer historySynchronizer
                                = new HistorySynchronizer(synchronizer.generateId(),
                                this.synchronizer.getId(),
                                this.synchronizer.getName(),
                                organization.getId(),
                                organization.getOrgName(),
                                Organizations.class.getSimpleName(),
                                "success",
                                synchronizer.getInstId());
                        this.historySynchronizerService.insert(historySynchronizer);
                    }
                }
            }

        } catch (NamingException e) {
            _logger.error("NamingException ", e);
        }

    }

    private ArrayList<Organizations> queryActiveDirectory() throws NamingException {
        String filter = "(&(objectClass=OrganizationalUnit))";
        if (StringUtils.isNotBlank(this.getSynchronizer().getOrgFilters())) {
            filter = this.getSynchronizer().getOrgFilters();
        }

        ArrayList<Organizations> orgsList = new ArrayList<Organizations>();
        long recordCount = 0;
        for (SearchResult sr : ldapUtils.search(filter)) {
            if (sr.getNameInNamespace().contains("OU=Domain Controllers") || StringUtils.isEmpty(sr.getName())) {
                _logger.info("Skip '' or 'OU=Domain Controllers' .");
                continue;
            }
            _logger.debug("Sync OrganizationalUnit {} , name [{}] , NameInNamespace [{}]",
                    (++recordCount), sr.getName(), sr.getNameInNamespace());

            HashMap<String, Attribute> attributeMap = new HashMap<>();
            NamingEnumeration<? extends Attribute> attrs = sr.getAttributes().getAll();
            while (null != attrs && attrs.hasMoreElements()) {
                Attribute objAttrs = attrs.nextElement();
                _logger.trace("attribute {} : {}",
                        objAttrs.getID(),
                        ActiveDirectoryUtils.getAttrStringValue(objAttrs)
                );
                attributeMap.put(objAttrs.getID().toLowerCase(), objAttrs);
            }

            orgsList.add(buildOrganization(attributeMap, sr.getName(), sr.getNameInNamespace()));
        }
        return orgsList;
    }

    public SynchroRelated buildSynchroRelated(Organizations organization, String ldapDN, String name) {
        return new SynchroRelated(
                organization.getId(),
                organization.getOrgName(),
                organization.getOrgName(),
                Organizations.CLASS_TYPE,
                synchronizer.getId(),
                synchronizer.getName(),
                ldapDN,
                name,
                "",
                organization.getParentId(),
                synchronizer.getInstId());
    }

    public Organizations buildOrganization(HashMap<String, Attribute> attributeMap, String name, String nameInNamespace) {
        try {
            Organizations org = new Organizations();
            org.setLdapDn(nameInNamespace);
            String[] namePaths = name.replaceAll(",OU=", "/")
                    .replaceAll("OU=", "/")
                    .replaceAll(",ou=", "/")
                    .replaceAll("ou=", "/")
                    .split("/");
            String namePah = "/" + rootOrganization.getOrgName();
            for (int i = namePaths.length - 1; i >= 0; i--) {
                namePah = namePah + "/" + namePaths[i];
            }

            namePah = namePah.substring(0, namePah.length() - 1);

            org.setId(org.generateId());
            org.setOrgCode(org.getId());
            org.setNamePath(namePah);
            org.setLevel(namePaths.length);
            org.setOrgName(LdapUtils.getAttributeStringValue(OrganizationalUnit.OU, attributeMap));
            org.setFullName(org.getOrgName());
            org.setType("department");
            org.setCountry(LdapUtils.getAttributeStringValue(OrganizationalUnit.CO, attributeMap));
            org.setRegion(LdapUtils.getAttributeStringValue(OrganizationalUnit.ST, attributeMap));
            org.setLocality(LdapUtils.getAttributeStringValue(OrganizationalUnit.L, attributeMap));
            org.setStreet(LdapUtils.getAttributeStringValue(OrganizationalUnit.STREET, attributeMap));
            org.setPostalCode(LdapUtils.getAttributeStringValue(OrganizationalUnit.POSTALCODE, attributeMap));
            org.setDescription(LdapUtils.getAttributeStringValue(OrganizationalUnit.DESCRIPTION, attributeMap));
            org.setInstId(this.synchronizer.getInstId());
            org.setStatus(ConstsStatus.ACTIVE);

            _logger.debug("Organization {}", org);
            return org;
        } catch (NamingException e) {
            _logger.error("Failed to build Active Directory organization from {}", nameInNamespace, e);
            throw new IllegalStateException(
                    "Failed to build Active Directory organization from " + nameInNamespace, e);
        }
    }

    public Organizations buildOrgByFiledMap(HashMap<String, Attribute> attributeMap, String name, String nameInNamespace) {
        Organizations org = new Organizations();
        Map<String, String> filedMap = getFiledMap(Long.parseLong(synchronizer.getId()));
        String[] namePaths = name.replaceAll(",OU=", "/")
                .replaceAll("OU=", "/")
                .replaceAll(",ou=", "/")
                .replaceAll("ou=", "/")
                .split("/");
        String namePah = "/" + rootOrganization.getOrgName();
        for (int i = namePaths.length - 1; i >= 0; i--) {
            namePah = namePah + "/" + namePaths[i];
        }
        namePah = namePah.substring(0, namePah.length() - 1);

        org.setLdapDn(nameInNamespace);
        org.setNamePath(namePah);
        org.setId(org.generateId());
        org.setLevel(namePaths.length);
        org.setType("department");
        org.setInstId(this.synchronizer.getInstId());
        org.setStatus(ConstsStatus.ACTIVE);

        for (Map.Entry<String, String> entry : filedMap.entrySet()) {
            String orgProperty = entry.getKey();
            String sourceProperty = entry.getValue();
            try {
                Object sourceValue = null;
                if (attributeMap.keySet().contains(sourceProperty.toLowerCase())) {
                    sourceValue = LdapUtils.getAttributeStringValue(sourceProperty, attributeMap);
                } else {
                    sourceValue = getFieldValue(org, sourceProperty);
                }
                if (sourceValue != null) {
                    setFieldValue(org, orgProperty, sourceValue);
                }
            } catch (NoSuchMethodException | InvocationTargetException | IllegalAccessException | NamingException e) {
                _logger.error("Failed to map organization field '{}' from '{}'", orgProperty, sourceProperty, e);
                throw new IllegalStateException(
                        "Failed to map organization field '" + orgProperty + "' from '" + sourceProperty + "'", e);
            }
        }
        org.setOrgCode(org.getId());

        return org;
    }

    public Map<String, String> getFiledMap(Long jobId) {
        Map<String, String> filedMap = new HashMap<>();
        List<SynchroAssociation> syncJobConfigFieldList = synchroAssociationService.findBySyncId(jobId);
        for (SynchroAssociation element : syncJobConfigFieldList) {
            if (Integer.parseInt(element.getObjectType()) == ORG_TYPE.intValue()) {
                filedMap.put(element.getTargetField(), element.getSourceField());
            }
        }
        return filedMap;
    }

    public ActiveDirectoryUtils getLdapUtils() {
        return ldapUtils;
    }

    public void setLdapUtils(ActiveDirectoryUtils ldapUtils) {
        this.ldapUtils = ldapUtils;
    }

}
