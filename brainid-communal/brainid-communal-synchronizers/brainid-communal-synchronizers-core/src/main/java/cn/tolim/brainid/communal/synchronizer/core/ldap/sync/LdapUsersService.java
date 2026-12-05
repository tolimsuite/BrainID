package cn.tolim.brainid.communal.synchronizer.core.ldap.sync;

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
import cn.tolim.brainid.communal.synchronizer.core.ldap.constant.InetOrgPerson;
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

import static cn.tolim.brainid.communal.synchronizer.core.support.FieldUtil.getFieldValue;
import static cn.tolim.brainid.communal.synchronizer.core.support.FieldUtil.setFieldValue;

@Service
public class LdapUsersService extends AbstractSynchronizerService implements ISynchronizerService {
    final static Logger _logger = LoggerFactory.getLogger(LdapUsersService.class);

    private static final Integer USER_TYPE = 1;
    private static final String MODIFY_TIMESTAMP = "modifyTimestamp";
    LdapUtils ldapUtils;

    private SyncMode syncMode = SyncMode.FULL;
    private String incrementalCheckpoint;
    private String latestCheckpoint;

    @Override
    public void sync() {
        _logger.info("Sync Ldap Users ...");
        loadOrgsByInstId(this.synchronizer.getInstId(), Organizations.ROOT_ORG_ID);
        Instant runStart = Instant.now();
        boolean deltaSupported = syncMode == SyncMode.INCREMENTAL
                && DeltaCheckpoint.supports(ldapUtils.getConnection(), ldapUtils.getBaseDN(),
                MODIFY_TIMESTAMP);
        try {
            String filter = StringUtils.isNotBlank(this.getSynchronizer().getUserFilters()) ?
                    getSynchronizer().getUserFilters() : "(&(objectClass=inetOrgPerson))";
            if (deltaSupported && DeltaCheckpoint.isGeneralizedTime(incrementalCheckpoint)) {
                filter = "(&" + filter + "(" + MODIFY_TIMESTAMP + ">=" + incrementalCheckpoint + "))";
            }
            _logger.debug(" User filter {} ", filter);

            long recordCount = 0;
            for (SearchResult sr : ldapUtils.search(filter)) {
                _logger.debug("Sync User {} , name [{}] , NameInNamespace [{}]",
                        (++recordCount), sr.getName(), sr.getNameInNamespace());

                HashMap<String, Attribute> attributeMap = new HashMap<String, Attribute>();
                NamingEnumeration<? extends Attribute> attrs = sr.getAttributes().getAll();
                while (null != attrs && attrs.hasMoreElements()) {
                    Attribute objAttrs = attrs.nextElement();
                    _logger.trace("attribute {} : {}",
                            objAttrs.getID(),
                            LdapUtils.getAttrStringValue(objAttrs)
                    );
                    attributeMap.put(objAttrs.getID(), objAttrs);
                }
                String originId = DigestUtils.sha256B64(sr.getNameInNamespace());
                UserInfo userInfo = buildUserInfo(attributeMap, sr.getName(), sr.getNameInNamespace());
                userInfo.setPassword(userInfo.getUsername() + UserInfo.DEFAULT_PASSWORD_SUFFIX);
                userInfoService.saveOrUpdate(userInfo);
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
                _logger.info("Synchronized LDAP user {}", userInfo.getUsername());
            }

        } catch (NamingException e) {
            _logger.error("Sync Ldap Users error", e);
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

    public void postSync(UserInfo userInfo) {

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
            // department not synchronized, keep the user under the root organization instead of failing the whole sync
            _logger.warn("Organization {} not found for user {} , use root organization {}",
                    deptNamePath, nameInNamespace, rootOrganization.getNamePath());
            deptOrg = rootOrganization;
        }
        userInfo.setDepartment(deptOrg.getOrgName());
        userInfo.setDepartmentId(deptOrg.getId());

        try {
            userInfo.setId(userInfo.generateId());
            String cn = LdapUtils.getAttributeStringValue(InetOrgPerson.CN, attributeMap);
            String uid = LdapUtils.getAttributeStringValue(InetOrgPerson.UID, attributeMap);
            String sn = LdapUtils.getAttributeStringValue(InetOrgPerson.SN, attributeMap);
            String givenName = LdapUtils.getAttributeStringValue(InetOrgPerson.GIVENNAME, attributeMap);
            String initials = LdapUtils.getAttributeStringValue(InetOrgPerson.INITIALS, attributeMap);
            String displayName = LdapUtils.getAttributeStringValue(InetOrgPerson.DISPLAYNAME, attributeMap);
            userInfo.setFormattedName(sn + givenName);
            if (StringUtils.isBlank(uid)) {
                userInfo.setUsername(cn);
                userInfo.setWindowsAccount(cn);
            } else {
                userInfo.setUsername(uid);
                userInfo.setWindowsAccount(uid);
            }
            userInfo.setFamilyName(sn);
            userInfo.setGivenName(givenName);
            if (StringUtils.isBlank(initials)) {
                userInfo.setNickName(sn + givenName);
                userInfo.setNameZhShortSpell(sn + givenName);
            } else {
                userInfo.setNickName(initials);
                userInfo.setNameZhShortSpell(initials);
            }
            if (StringUtils.isBlank(displayName)) {
                userInfo.setDisplayName(sn + givenName);
            } else {
                userInfo.setDisplayName(displayName);
            }

            userInfo.setEmployeeNumber(LdapUtils.getAttributeStringValue(InetOrgPerson.EMPLOYEENUMBER, attributeMap));
            userInfo.setJobTitle(LdapUtils.getAttributeStringValue(InetOrgPerson.TITLE, attributeMap));
            userInfo.setWorkOfficeName(LdapUtils.getAttributeStringValue(InetOrgPerson.PHYSICALDELIVERYOFFICENAME, attributeMap));
            userInfo.setWorkEmail(LdapUtils.getAttributeStringValue(InetOrgPerson.MAIL, attributeMap));
            userInfo.setWorkRegion(LdapUtils.getAttributeStringValue(InetOrgPerson.ST, attributeMap));
            userInfo.setWorkLocality(LdapUtils.getAttributeStringValue(InetOrgPerson.L, attributeMap));
            userInfo.setWorkStreetAddress(LdapUtils.getAttributeStringValue(InetOrgPerson.STREET, attributeMap));
            userInfo.setWorkPostalCode(LdapUtils.getAttributeStringValue(InetOrgPerson.POSTALCODE, attributeMap));
            userInfo.setWorkAddressFormatted(LdapUtils.getAttributeStringValue(InetOrgPerson.POSTOFFICEBOX, attributeMap));
            userInfo.setWorkFax(LdapUtils.getAttributeStringValue(InetOrgPerson.FACSIMILETELEPHONENUMBER, attributeMap));

            userInfo.setHomePhoneNumber(LdapUtils.getAttributeStringValue(InetOrgPerson.HOMEPHONE, attributeMap));
            userInfo.setHomeAddressFormatted(LdapUtils.getAttributeStringValue(InetOrgPerson.HOMEPOSTALADDRESS, attributeMap));

            if ("".equals(LdapUtils.getAttributeStringValue(InetOrgPerson.MOBILE, attributeMap))) {
                userInfo.setMobile(userInfo.getId());
            } else {
                userInfo.setMobile(LdapUtils.getAttributeStringValue(InetOrgPerson.MOBILE, attributeMap));
            }

            userInfo.setPreferredLanguage(LdapUtils.getAttributeStringValue(InetOrgPerson.PREFERREDLANGUAGE, attributeMap));

            userInfo.setDescription(LdapUtils.getAttributeStringValue(InetOrgPerson.DESCRIPTION, attributeMap));
            userInfo.setUserState("RESIDENT");
            userInfo.setUserType("EMPLOYEE");
            userInfo.setTimeZone("Asia/Shanghai");
            userInfo.setStatus(1);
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
            _logger.error("Build user {} error", nameInNamespace, e);
        }
        return userInfo;
    }

    public UserInfo buildUserInfoByFieldMap(HashMap<String, Attribute> attributeMap, String name, String nameInNamespace) {
        UserInfo userInfo = new UserInfo();
        Map<String, String> fieldMap = getFieldMap(Long.parseLong(synchronizer.getId()));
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
            // department not synchronized, keep the user under the root organization instead of failing the whole sync
            _logger.warn("Organization {} not found for user {} , use root organization {}",
                    deptNamePath, nameInNamespace, rootOrganization.getNamePath());
            deptOrg = rootOrganization;
        }

        userInfo.setLdapDn(nameInNamespace);
        userInfo.setId(userInfo.generateId());
        userInfo.setUserState("RESIDENT");
        userInfo.setUserType("EMPLOYEE");
        userInfo.setTimeZone("Asia/Shanghai");
        userInfo.setStatus(1);
        userInfo.setInstId(this.synchronizer.getInstId());

        for (Map.Entry<String, String> entry : fieldMap.entrySet()) {
            String targetAttr = entry.getKey();
            String sourceAttr = entry.getValue();
            String value = null;
            try {

                if (!attributeMap.keySet().contains(sourceAttr.toLowerCase())) {
                    value = (String) getFieldValue(deptOrg, sourceAttr);
                    if (value != null) {
                        setFieldValue(userInfo, targetAttr, value);
                        continue;
                    }
                }
                value = LdapUtils.getAttributeStringValue(sourceAttr, attributeMap);
                if ("formattedName".equals(targetAttr)) {
                    userInfo.setFormattedName(LdapUtils.getAttributeStringValue(InetOrgPerson.SN, attributeMap) +
                            LdapUtils.getAttributeStringValue(InetOrgPerson.GIVENNAME, attributeMap));
                    continue;
                }
                if ("username".equals(targetAttr) || "windowsAccount".equals(targetAttr)) {
                    if ("uid".equals(sourceAttr) && StringUtils.isBlank(value)) {
                        value = LdapUtils.getAttributeStringValue(InetOrgPerson.CN, attributeMap);
                    } else {
                        value = LdapUtils.getAttributeStringValue(InetOrgPerson.UID, attributeMap);
                    }
                } else if ("nickName".equals(targetAttr) || "nameZhShortSpell".equals(targetAttr)) {
                    if ("initials".equals(sourceAttr) && StringUtils.isBlank(value)) {
                        value = LdapUtils.getAttributeStringValue(InetOrgPerson.SN, attributeMap) +
                                LdapUtils.getAttributeStringValue(InetOrgPerson.GIVENNAME, attributeMap);
                    } else {
                        value = LdapUtils.getAttributeStringValue(InetOrgPerson.INITIALS, attributeMap);
                    }

                } else if ("displayName".equals(targetAttr)) {
                    if ("displayName".equals(sourceAttr) && StringUtils.isBlank(value)) {
                        value = LdapUtils.getAttributeStringValue(InetOrgPerson.SN, attributeMap) +
                                LdapUtils.getAttributeStringValue(InetOrgPerson.GIVENNAME, attributeMap);
                    } else {
                        value = LdapUtils.getAttributeStringValue(InetOrgPerson.DISPLAYNAME, attributeMap);
                    }
                } else if ("mobile".equals(targetAttr)) {
                    if ("mobile".equals(sourceAttr) && StringUtils.isBlank(value)) {
                        value = (String) getFieldValue(userInfo, "id");
                    } else {
                        value = LdapUtils.getAttributeStringValue(InetOrgPerson.MOBILE, attributeMap);
                    }
                }

                setFieldValue(userInfo, targetAttr, value);
            } catch (NoSuchMethodException | InvocationTargetException | IllegalAccessException e) {
                _logger.error("Set field {} of user {} error", targetAttr, nameInNamespace, e);
            } catch (NamingException e) {
                throw new RuntimeException(e);
            }

        }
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
        Map<String, String> userFieldMap = new HashMap<>();
        List<SynchroAssociation> syncJobConfigFieldList = synchroAssociationService.findBySyncId(jobId);
        for (SynchroAssociation element : syncJobConfigFieldList) {
            if (Integer.parseInt(element.getObjectType()) == USER_TYPE.intValue()) {
                userFieldMap.put(element.getTargetField(), element.getSourceField());
            }
        }
        return userFieldMap;
    }

    public LdapUtils getLdapUtils() {
        return ldapUtils;
    }

    public void setLdapUtils(LdapUtils ldapUtils) {
        this.ldapUtils = ldapUtils;
    }

}
