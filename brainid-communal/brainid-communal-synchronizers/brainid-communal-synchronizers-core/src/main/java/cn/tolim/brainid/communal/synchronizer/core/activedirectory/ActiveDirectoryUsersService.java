package cn.tolim.brainid.communal.synchronizer.core.activedirectory;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.crypto.password.DigestUtils;
import cn.tolim.brainid.communal.data.history.entity.HistorySynchronizer;
import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.synchronizer.entity.SynchroAssociation;
import cn.tolim.brainid.communal.data.synchronizer.entity.SynchroRelated;
import cn.tolim.brainid.communal.synchronizer.core.contract.AbstractSynchronizerService;
import cn.tolim.brainid.communal.synchronizer.core.contract.ISynchronizerService;
import cn.tolim.brainid.communal.synchronizer.core.contract.SyncMode;
import cn.tolim.brainid.communal.synchronizer.core.ldap.DeltaCheckpoint;
import cn.tolim.brainid.communal.synchronizer.core.ldap.LdapUtils;
import cn.tolim.brainid.communal.synchronizer.core.ldap.activedirectory.ActiveDirectoryUser;
import cn.tolim.brainid.communal.synchronizer.core.ldap.activedirectory.ActiveDirectoryUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import javax.naming.NamingEnumeration;
import javax.naming.NamingException;
import javax.naming.directory.Attribute;
import javax.naming.directory.SearchResult;
import java.lang.reflect.InvocationTargetException;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static cn.tolim.brainid.communal.synchronizer.core.support.FieldUtil.setFieldValue;

@Service
public class ActiveDirectoryUsersService extends AbstractSynchronizerService implements ISynchronizerService {
    final static Logger _logger = LoggerFactory.getLogger(ActiveDirectoryUsersService.class);

    private static final Integer USER_TYPE = 1;
    private static final String WHEN_CHANGED = "whenChanged";
    ActiveDirectoryUtils ldapUtils;

    private SyncMode syncMode = SyncMode.FULL;
    private String incrementalCheckpoint;
    private String latestCheckpoint;

    @Override
    public void sync() {
        _logger.info("Sync ActiveDirectory Users...");
        loadOrgsByInstId(this.synchronizer.getInstId(), Organizations.ROOT_ORG_ID);
        Instant runStart = Instant.now();
        boolean deltaSupported = syncMode == SyncMode.INCREMENTAL
                && DeltaCheckpoint.supports(ldapUtils.getConnection(), ldapUtils.getBaseDN(),
                WHEN_CHANGED);
        try {
            String filter = StringUtils.isNotBlank(this.getSynchronizer().getUserFilters()) ?
                    getSynchronizer().getUserFilters() : "(&(objectClass=User))";
            if (deltaSupported && DeltaCheckpoint.isGeneralizedTime(incrementalCheckpoint)) {
                filter = "(&" + filter + "(" + WHEN_CHANGED + ">=" + incrementalCheckpoint + "))";
            }

            long recordCount = 0;
            for (SearchResult sr : ldapUtils.search(filter)) {
                if (sr.getNameInNamespace().contains("CN=Users,")
                        || sr.getNameInNamespace().contains("OU=Domain Controllers,")) {
                    _logger.trace("Skip 'CN=Users' or 'OU=Domain Controllers' . ");
                    continue;
                }
                _logger.debug("Sync User {} , name [{}] , NameInNamespace [{}]",
                        (++recordCount), sr.getName(), sr.getNameInNamespace());

                HashMap<String, Attribute> attributeMap = new HashMap<String, Attribute>();
                NamingEnumeration<? extends Attribute> attrs = sr.getAttributes().getAll();
                while (null != attrs && attrs.hasMoreElements()) {
                    Attribute objAttrs = attrs.nextElement();
                    _logger.trace("attribute {} : {}",
                            objAttrs.getID(),
                            ActiveDirectoryUtils.getAttrStringValue(objAttrs)
                    );
                    attributeMap.put(objAttrs.getID().toLowerCase(), objAttrs);
                }

                String originId = DigestUtils.sha256B64(sr.getNameInNamespace());

                UserInfo userInfo = buildUserInfo(attributeMap, sr.getName(), sr.getNameInNamespace());
                userInfo.setPassword(userInfo.getUsername() + UserInfo.DEFAULT_PASSWORD_SUFFIX);
                userInfoService.saveOrUpdate(userInfo);
                _logger.info("Synchronized Active Directory user {}", userInfo.getUsername());

                SynchroRelated synchroRelated = new SynchroRelated(
                        userInfo.getId(),
                        userInfo.getUsername(),
                        userInfo.getDisplayName(),
                        UserInfo.CLASS_TYPE,
                        synchronizer.getId(),
                        synchronizer.getName(),
                        originId,
                        userInfo.getDisplayName(),
                        "",
                        "",
                        synchronizer.getInstId());

                synchroRelatedService.updateSynchroRelated(
                        this.synchronizer, synchroRelated, UserInfo.CLASS_TYPE);
            }

        } catch (NamingException e) {
            _logger.error("NamingException ", e);
        }
        // the position is recorded before the run started, so a failed run is replayed by the next delta
        latestCheckpoint = deltaSupported ? DeltaCheckpoint.of(runStart) : null;
    }

    @Override
    public void setSyncMode(SyncMode syncMode) {
        this.syncMode = syncMode;
        this.latestCheckpoint = null;
    }

    @Override
    public void setIncrementalCheckpoint(String lastValue) {
        this.incrementalCheckpoint = lastValue;
        this.latestCheckpoint = null;
    }

    @Override
    public String checkpointAfterRun() {
        return latestCheckpoint;
    }

    public UserInfo buildUserInfo(HashMap<String, Attribute> attributeMap, String name, String nameInNamespace) {

        UserInfo userInfo = new UserInfo();
        userInfo.setLdapDn(nameInNamespace);
        String[] namePaths = name.replaceAll(",OU=", "/")
                .replaceAll("OU=", "/")
                .replaceAll(",ou=", "/")
                .replaceAll("ou=", "/")
                .split("/");

        String namePah = "/" + rootOrganization.getOrgName();
        for (int i = namePaths.length - 1; i >= 0; i--) {
            namePah = namePah + "/" + namePaths[i];
        }

        namePah = namePah.substring(0, namePah.length());
        String deptNamePath = namePah.substring(0, namePah.lastIndexOf("/"));
        _logger.info("deptNamePath  " + deptNamePath);

        Organizations deptOrg = orgsNamePathMap.get(deptNamePath);
        if (deptOrg == null) {
            deptOrg = rootOrganization;
        }

        userInfo.setDepartment(deptOrg.getOrgName());
        userInfo.setDepartmentId(deptOrg.getId());
        try {
            userInfo.setId(userInfo.generateId());
            userInfo.setFormattedName(LdapUtils.getAttributeStringValue(ActiveDirectoryUser.CN, attributeMap));
            userInfo.setUsername(LdapUtils.getAttributeStringValue(ActiveDirectoryUser.SAMACCOUNTNAME, attributeMap));
            userInfo.setWindowsAccount(LdapUtils.getAttributeStringValue(ActiveDirectoryUser.SAMACCOUNTNAME, attributeMap));

            userInfo.setFamilyName(LdapUtils.getAttributeStringValue(ActiveDirectoryUser.SN, attributeMap));
            userInfo.setGivenName(LdapUtils.getAttributeStringValue(ActiveDirectoryUser.GIVENNAME, attributeMap));
            userInfo.setNickName(LdapUtils.getAttributeStringValue(ActiveDirectoryUser.INITIALS, attributeMap));
            userInfo.setNameZhShortSpell(LdapUtils.getAttributeStringValue(ActiveDirectoryUser.INITIALS, attributeMap));
            userInfo.setDisplayName(LdapUtils.getAttributeStringValue(ActiveDirectoryUser.DISPLAYNAME, attributeMap));
            userInfo.setDescription(LdapUtils.getAttributeStringValue(ActiveDirectoryUser.DESCRIPTION, attributeMap));
            userInfo.setWorkPhoneNumber(LdapUtils.getAttributeStringValue(ActiveDirectoryUser.TELEPHONENUMBER, attributeMap));
            userInfo.setWorkOfficeName(LdapUtils.getAttributeStringValue(ActiveDirectoryUser.PHYSICALDELIVERYOFFICENAME, attributeMap));
            userInfo.setWorkEmail(LdapUtils.getAttributeStringValue(ActiveDirectoryUser.MAIL, attributeMap));
            userInfo.setWebSite(LdapUtils.getAttributeStringValue(ActiveDirectoryUser.WWWHOMEPAGE, attributeMap));
            userInfo.setWorkCountry(LdapUtils.getAttributeStringValue(ActiveDirectoryUser.CO, attributeMap));
            userInfo.setWorkRegion(LdapUtils.getAttributeStringValue(ActiveDirectoryUser.ST, attributeMap));
            userInfo.setWorkLocality(LdapUtils.getAttributeStringValue(ActiveDirectoryUser.L, attributeMap));
            userInfo.setWorkStreetAddress(LdapUtils.getAttributeStringValue(ActiveDirectoryUser.STREETADDRESS, attributeMap));
            userInfo.setWorkPostalCode(LdapUtils.getAttributeStringValue(ActiveDirectoryUser.POSTALCODE, attributeMap));
            userInfo.setWorkAddressFormatted(LdapUtils.getAttributeStringValue(ActiveDirectoryUser.POSTOFFICEBOX, attributeMap));

            if ("".equals(LdapUtils.getAttributeStringValue(ActiveDirectoryUser.MOBILE, attributeMap))) {
                userInfo.setMobile(userInfo.getId());
            } else {
                userInfo.setMobile(LdapUtils.getAttributeStringValue(ActiveDirectoryUser.MOBILE, attributeMap));
            }
            userInfo.setHomePhoneNumber(LdapUtils.getAttributeStringValue(ActiveDirectoryUser.HOMEPHONE, attributeMap));
            userInfo.setWorkFax(LdapUtils.getAttributeStringValue(ActiveDirectoryUser.FACSIMILETELEPHONENUMBER, attributeMap));
            userInfo.setHomeAddressFormatted(LdapUtils.getAttributeStringValue(ActiveDirectoryUser.INFO, attributeMap));

            userInfo.setDivision(LdapUtils.getAttributeStringValue(ActiveDirectoryUser.COMPANY, attributeMap));
            userInfo.setJobTitle(LdapUtils.getAttributeStringValue(ActiveDirectoryUser.TITLE, attributeMap));
            userInfo.setUserState("RESIDENT");
            userInfo.setUserType("EMPLOYEE");
            userInfo.setTimeZone("Asia/Shanghai");
            userInfo.setStatus(ConstsStatus.ACTIVE);
            userInfo.setInstId(this.synchronizer.getInstId());

            HistorySynchronizer historySynchronizer = new HistorySynchronizer();
            historySynchronizer.setId(historySynchronizer.generateId());
            historySynchronizer.setSyncId(this.synchronizer.getId());
            historySynchronizer.setSyncName(this.synchronizer.getName());
            historySynchronizer.setObjectId(userInfo.getId());
            historySynchronizer.setObjectName(userInfo.getUsername());
            historySynchronizer.setObjectType(UserInfo.class.getSimpleName());
            historySynchronizer.setInstId(synchronizer.getInstId());
            historySynchronizer.setResult("success");
            this.historySynchronizerService.insert(historySynchronizer);

        } catch (NamingException e) {
            _logger.error("Failed to build Active Directory user from {}", nameInNamespace, e);
            throw new IllegalStateException("Failed to build Active Directory user from " + nameInNamespace, e);
        }
        return userInfo;
    }

    public UserInfo buildUserInfoByFieldMap(HashMap<String, Attribute> attributeMap, String name, String nameInNamespace) {
        UserInfo userInfo = new UserInfo();
        userInfo.setLdapDn(nameInNamespace);
        userInfo.setId(userInfo.generateId());
        String[] namePaths = name.replaceAll(",OU=", "/")
                .replaceAll("OU=", "/")
                .replaceAll(",ou=", "/")
                .replaceAll("ou=", "/")
                .split("/");

        String namePah = "/" + rootOrganization.getOrgName();
        for (int i = namePaths.length - 1; i >= 0; i--) {
            namePah = namePah + "/" + namePaths[i];
        }

        namePah = namePah.substring(0, namePah.length());
        String deptNamePath = namePah.substring(0, namePah.lastIndexOf("/"));
        _logger.info("deptNamePath  " + deptNamePath);

        Organizations deptOrg = orgsNamePathMap.get(deptNamePath);
        if (deptOrg == null) {
            deptOrg = rootOrganization;
        }
        Map<String, String> fieldMap = getFieldMap(Long.parseLong(synchronizer.getId()));
        for (Map.Entry<String, String> entry : fieldMap.entrySet()) {
            String userInfoProperty = entry.getKey();
            String sourceProperty = entry.getValue();
            try {

                if ("orgName".equals(sourceProperty)) {
                    userInfo.setDepartment(deptOrg.getOrgName());
                    continue;
                }
                if ("id".equals(sourceProperty)) {
                    userInfo.setDepartmentId(deptOrg.getId());
                    continue;
                }
                if ("mobile".equals(sourceProperty)) {
                    userInfo.setMobile("".equals(LdapUtils.getAttributeStringValue(sourceProperty, attributeMap)) ?
                            userInfo.getId() : LdapUtils.getAttributeStringValue(sourceProperty, attributeMap));
                    continue;
                }
                Object sourceValue = LdapUtils.getAttributeStringValue(sourceProperty, attributeMap);
                if (sourceValue != null) {
                    setFieldValue(userInfo, userInfoProperty, sourceValue);
                }
            } catch (NoSuchMethodException | InvocationTargetException | IllegalAccessException e) {
                _logger.error("Failed to map user field '{}' from '{}'", userInfoProperty, sourceProperty, e);
                throw new IllegalStateException(
                        "Failed to map user field '" + userInfoProperty + "' from '" + sourceProperty + "'", e);
            } catch (NamingException e) {
                _logger.error("Failed to read LDAP value for user field '{}' from '{}'",
                        userInfoProperty, sourceProperty, e);
                throw new IllegalStateException(
                        "Failed to read LDAP value for user field '" + userInfoProperty + "' from '" + sourceProperty + "'", e);
            }
        }

        userInfo.setLdapDn(nameInNamespace);
        userInfo.setUserState("RESIDENT");
        userInfo.setUserType("EMPLOYEE");
        userInfo.setTimeZone("Asia/Shanghai");
        userInfo.setStatus(ConstsStatus.ACTIVE);
        userInfo.setInstId(this.synchronizer.getInstId());

        HistorySynchronizer historySynchronizer = new HistorySynchronizer();
        historySynchronizer.setId(historySynchronizer.generateId());
        historySynchronizer.setSyncId(this.synchronizer.getId());
        historySynchronizer.setSyncName(this.synchronizer.getName());
        historySynchronizer.setObjectId(userInfo.getId());
        historySynchronizer.setObjectName(userInfo.getUsername());
        historySynchronizer.setObjectType(UserInfo.class.getSimpleName());
        historySynchronizer.setInstId(synchronizer.getInstId());
        historySynchronizer.setResult("success");
        this.historySynchronizerService.insert(historySynchronizer);

        return userInfo;
    }

    public Map<String, String> getFieldMap(Long jobId) {
        Map<String, String> fieldMap = new HashMap<>();
        List<SynchroAssociation> syncJobConfigFieldList = synchroAssociationService.findBySyncId(jobId);
        for (SynchroAssociation element : syncJobConfigFieldList) {
            if (Integer.parseInt(element.getObjectType()) == USER_TYPE.intValue()) {
                fieldMap.put(element.getTargetField(), element.getSourceField());
            }
        }
        return fieldMap;
    }

    public ActiveDirectoryUtils getLdapUtils() {
        return ldapUtils;
    }

    public void setLdapUtils(ActiveDirectoryUtils ldapUtils) {
        this.ldapUtils = ldapUtils;
    }
}
