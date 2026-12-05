package cn.tolim.brainid.communal.data.idm.entity;

import cn.tolim.brainid.communal.crypto.codec.Base64Utils;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import org.apache.commons.lang3.StringUtils;
import cn.tolim.brainid.communal.data.jpa.annotations.PartitionKey;
import cn.tolim.brainid.communal.data.jpa.entity.JpaEntity;

import java.io.Serializable;
import java.util.Date;
import java.util.HashMap;
import java.util.List;


@Entity
@Table(name = "brainid_userinfo")
public class UserInfo extends JpaEntity implements Serializable {
    public static final String CLASS_TYPE = "UserInfo";
    public static final String DEFAULT_PASSWORD_SUFFIX = "BrainID@888";
    private static final long serialVersionUID = 6402443942083382236L;
    @Column
    protected String username;
    @Column
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    protected String password;
    @Column
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    protected String decipherable;
    @Column
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    protected String sharedSecret;
    @Column
    protected String sharedCounter;
    @Column
    protected String userType;
    @Column
    protected String userState;
    @Column
    protected String windowsAccount;
    @Column
    protected String displayName;
    @Column
    protected String nickName;
    @Column
    protected String nameZhSpell;
    @Column
    protected String nameZhShortSpell;
    @Column
    protected String givenName;
    @Column
    protected String middleName;
    @Column
    protected String familyName;
    @Column
    protected String honorificPrefix;
    @Column
    protected String honorificSuffix;
    @Column
    protected String formattedName;
    @Column
    protected int married;
    @Column
    protected int gender;
    @Column
    protected String birthDate;
    @JsonIgnore
    @Column
    protected byte[] picture;
    protected String pictureBase64;
    protected String pictureId;
    @Column
    protected int idType;
    @Column
    protected String idCardNo;
    @Column
    protected String education;
    @Column
    protected String graduateFrom;
    @Column
    protected String graduateDate;
    @Column
    protected String webSite;
    @Column
    protected String startWorkDate;
    @Column
    @JsonFormat(shape = JsonFormat.Shape.STRING)
    protected int authnType;
    @Column
    protected String email;
    protected int emailVerified;
    @Column
    protected String mobile;
    protected int mobileVerified;
    protected String passwordQuestion;
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    protected String passwordAnswer;
    @Column
    protected int appLoginAuthnType;
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    protected String appLoginPassword;
    protected String protectedApps;
    @JsonIgnore
    protected HashMap<String, String> protectedAppsMap;
    protected Date passwordLastSetTime;
    protected int badPasswordCount;
    protected Date badPasswordTime;
    protected Date unLockTime;
    protected int isLocked;
    protected Date lastLoginTime;
    protected String lastLoginIp;
    protected Date lastLogoffTime;
    protected int passwordSetType;
    protected Integer loginCount;
    protected String regionHistory;
    protected String passwordHistory;
    @Column
    protected String locale;
    @Column
    protected String timeZone;
    @Column
    protected String preferredLanguage;
    @Column
    protected String workCountry;
    @Column
    protected String workRegion;
    @Column
    protected String workLocality;
    @Column
    protected String workStreetAddress;
    @Column
    protected String workAddressFormatted;
    @Column
    protected String workEmail;
    @Column
    protected String workPhoneNumber;
    @Column
    protected String workPostalCode;
    @Column
    protected String workFax;
    protected String workOfficeName;
    @Column
    protected String homeCountry;
    @Column
    protected String homeRegion;
    @Column
    protected String homeLocality;
    @Column
    protected String homeStreetAddress;
    @Column
    protected String homeAddressFormatted;
    @Column
    protected String homeEmail;
    @Column
    protected String homePhoneNumber;
    @Column
    protected String homePostalCode;
    @Column
    protected String homeFax;
    @Column
    protected String employeeNumber;
    @Column
    protected String costCenter;
    @Column
    protected String organization;
    @Column
    protected String division;
    @Column
    protected String departmentId;
    @Column
    protected String department;
    @Column
    protected String jobTitle;
    @Column
    protected String jobLevel;
    @Column
    protected String managerId;
    @Column
    protected String manager;
    @Column
    protected String assistantId;
    @Column
    protected String assistant;
    @Column
    protected String entryDate;
    @Column
    protected String quitDate;
    @Column
    protected String defineIm;
    protected int weixinFollow;
    protected String theme;
    protected String extraAttribute;
    protected String extraAttributeName;
    protected String extraAttributeValue;
    @JsonIgnore
    protected HashMap<String, String> extraAttributeMap;
    protected int online;
    @Column
    protected String ldapDn;
    protected int gridList;
    String sessionId;
    @Id
    @Column
    @GeneratedValue
    String id;
    @Column
    String createdBy;
    @Column
    Date createdDate;
    @Column
    String modifiedBy;
    @Column
    Date modifiedDate;
    @Column
    int status;
    @Column
    String description;
    String syncId;
    String syncName;
    String originId;
    String originId2;
    List<Organizations> depts;
    @Column
    @PartitionKey
    private String instId;
    @Column
    private String orgId;
    private String instName;

    public UserInfo() {
        super();
    }

    public UserInfo(String username) {
        super();
        this.username = username;
    }

    public UserInfo(String username, String password) {
        super();
        this.username = username;
        this.password = password;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public String getPictureBase64() {
        return pictureBase64;
    }

    public void setPictureBase64(String pictureBase64) {
        this.pictureBase64 = pictureBase64;
    }

    public void transPictureBase64() {
        if (picture != null) {
            this.pictureBase64 = Base64Utils.encodeImage(picture);
        }
    }

    public byte[] getPicture() {
        return picture;
    }

    public void setPicture(byte[] picture) {
        this.picture = picture;
    }

    public HashMap<String, String> getProtectedAppsMap() {
        if (protectedAppsMap == null) {
            protectedAppsMap = new HashMap<>();
        }
        if (StringUtils.isNotEmpty(protectedApps)) {
            String[] apps = protectedApps.split(",");

            for (String appid : apps) {
                protectedAppsMap.put(appid, appid);
            }
        }
        return protectedAppsMap;
    }

    public void setProtectedAppsMap(HashMap<String, String> protectedAppsMap) {
        this.protectedAppsMap = protectedAppsMap;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getWorkOfficeName() {
        return workOfficeName;
    }

    public void setWorkOfficeName(String workOfficeName) {
        this.workOfficeName = workOfficeName;
    }

    public String getDecipherable() {
        return decipherable;
    }

    public void setDecipherable(String decipherable) {
        this.decipherable = decipherable;
    }

    public String getSharedSecret() {
        return sharedSecret;
    }

    public void setSharedSecret(String sharedSecret) {
        this.sharedSecret = sharedSecret;
    }

    public String getSharedCounter() {
        return sharedCounter;
    }

    public void setSharedCounter(String sharedCounter) {
        this.sharedCounter = sharedCounter;
    }

    public String getUserType() {
        return userType;
    }

    public void setUserType(String userType) {
        this.userType = userType;
    }

    public String getWindowsAccount() {
        return windowsAccount;
    }

    public void setWindowsAccount(String windowsAccount) {
        this.windowsAccount = windowsAccount;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public String getNickName() {
        return nickName;
    }

    public void setNickName(String nickName) {
        this.nickName = nickName;
    }

    public String getEducation() {
        return education;
    }

    public void setEducation(String education) {
        this.education = education;
    }

    public String getGraduateFrom() {
        return graduateFrom;
    }

    public void setGraduateFrom(String graduateFrom) {
        this.graduateFrom = graduateFrom;
    }

    public String getGraduateDate() {
        return graduateDate;
    }

    public void setGraduateDate(String graduateDate) {
        this.graduateDate = graduateDate;
    }

    public String getNameZhSpell() {
        return nameZhSpell;
    }

    public void setNameZhSpell(String nameZhSpell) {
        this.nameZhSpell = nameZhSpell;
    }

    public String getNameZhShortSpell() {
        return nameZhShortSpell;
    }

    public void setNameZhShortSpell(String nameZhShortSpell) {
        this.nameZhShortSpell = nameZhShortSpell;
    }

    public String getGivenName() {
        return givenName;
    }

    public void setGivenName(String givenName) {
        this.givenName = givenName;
    }

    public String getMiddleName() {
        return middleName;
    }

    public void setMiddleName(String middleName) {
        this.middleName = middleName;
    }

    public String getFamilyName() {
        return familyName;
    }

    public void setFamilyName(String familyName) {
        this.familyName = familyName;
    }

    public String getHonorificPrefix() {
        return honorificPrefix;
    }

    public void setHonorificPrefix(String honorificPrefix) {
        this.honorificPrefix = honorificPrefix;
    }

    public String getHonorificSuffix() {
        return honorificSuffix;
    }

    public void setHonorificSuffix(String honorificSuffix) {
        this.honorificSuffix = honorificSuffix;
    }

    public String getFormattedName() {
        return formattedName;
    }

    public void setFormattedName(String formattedName) {
        this.formattedName = formattedName;
    }

    public int getMarried() {
        return married;
    }

    public void setMarried(int married) {
        this.married = married;
    }

    public int getGender() {
        return gender;
    }

    public void setGender(int gender) {
        this.gender = gender;
    }

    public String getBirthDate() {
        return birthDate;
    }

    public void setBirthDate(String birthDate) {
        this.birthDate = birthDate;
    }

    public String getPictureId() {
        return pictureId;
    }

    public void setPictureId(String pictureId) {
        this.pictureId = pictureId;
    }

    public int getIdType() {
        return idType;
    }

    public void setIdType(int idType) {
        this.idType = idType;
    }

    public String getIdCardNo() {
        return idCardNo;
    }

    public void setIdCardNo(String idCardNo) {
        this.idCardNo = idCardNo;
    }

    public String getWebSite() {
        return webSite;
    }

    public void setWebSite(String webSite) {
        this.webSite = webSite;
    }

    public String getStartWorkDate() {
        return startWorkDate;
    }

    public void setStartWorkDate(String startWorkDate) {
        this.startWorkDate = startWorkDate;
    }

    public int getAuthnType() {
        return authnType;
    }

    public void setAuthnType(int authnType) {
        this.authnType = authnType;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public int getEmailVerified() {
        return emailVerified;
    }

    public void setEmailVerified(int emailVerified) {
        this.emailVerified = emailVerified;
    }

    public String getMobile() {
        return mobile;
    }

    public void setMobile(String mobile) {
        this.mobile = mobile;
    }

    public int getMobileVerified() {
        return mobileVerified;
    }

    public void setMobileVerified(int mobileVerified) {
        this.mobileVerified = mobileVerified;
    }

    public String getPasswordQuestion() {
        return passwordQuestion;
    }

    public void setPasswordQuestion(String passwordQuestion) {
        this.passwordQuestion = passwordQuestion;
    }

    public String getPasswordAnswer() {
        return passwordAnswer;
    }

    public void setPasswordAnswer(String passwordAnswer) {
        this.passwordAnswer = passwordAnswer;
    }

    public int getAppLoginAuthnType() {
        return appLoginAuthnType;
    }

    public void setAppLoginAuthnType(int appLoginAuthnType) {
        this.appLoginAuthnType = appLoginAuthnType;
    }

    public String getAppLoginPassword() {
        return appLoginPassword;
    }

    public void setAppLoginPassword(String appLoginPassword) {
        this.appLoginPassword = appLoginPassword;
    }

    public String getProtectedApps() {
        return protectedApps;
    }

    public void setProtectedApps(String protectedApps) {
        this.protectedApps = protectedApps;
    }

    public int getBadPasswordCount() {
        return badPasswordCount;
    }

    public void setBadPasswordCount(int badPasswordCount) {
        this.badPasswordCount = badPasswordCount;
    }

    public int getIsLocked() {
        return isLocked;
    }

    public void setIsLocked(int isLocked) {
        this.isLocked = isLocked;
    }

    public int getPasswordSetType() {
        return passwordSetType;
    }

    public void setPasswordSetType(int passwordSetType) {
        this.passwordSetType = passwordSetType;
    }

    public String getLocale() {
        return locale;
    }

    public void setLocale(String locale) {
        this.locale = locale;
    }

    public String getTimeZone() {
        return timeZone;
    }

    public void setTimeZone(String timeZone) {
        this.timeZone = timeZone;
    }

    public String getPreferredLanguage() {
        return preferredLanguage;
    }

    public void setPreferredLanguage(String preferredLanguage) {
        this.preferredLanguage = preferredLanguage;
    }

    public String getWorkCountry() {
        return workCountry;
    }

    public void setWorkCountry(String workCountry) {
        this.workCountry = workCountry;
    }

    public String getWorkRegion() {
        return workRegion;
    }

    public void setWorkRegion(String workRegion) {
        this.workRegion = workRegion;
    }

    public String getWorkLocality() {
        return workLocality;
    }

    public void setWorkLocality(String workLocality) {
        this.workLocality = workLocality;
    }

    public String getWorkStreetAddress() {
        return workStreetAddress;
    }

    public void setWorkStreetAddress(String workStreetAddress) {
        this.workStreetAddress = workStreetAddress;
    }

    public String getWorkAddressFormatted() {
        return workAddressFormatted;
    }

    public void setWorkAddressFormatted(String workAddressFormatted) {
        this.workAddressFormatted = workAddressFormatted;
    }

    public String getWorkEmail() {
        return workEmail;
    }

    public void setWorkEmail(String workEmail) {
        this.workEmail = workEmail;
    }

    public String getWorkPhoneNumber() {
        return workPhoneNumber;
    }

    public void setWorkPhoneNumber(String workPhoneNumber) {
        this.workPhoneNumber = workPhoneNumber;
    }

    public String getWorkPostalCode() {
        return workPostalCode;
    }

    public void setWorkPostalCode(String workPostalCode) {
        this.workPostalCode = workPostalCode;
    }

    public String getWorkFax() {
        return workFax;
    }

    public void setWorkFax(String workFax) {
        this.workFax = workFax;
    }

    public String getHomeCountry() {
        return homeCountry;
    }

    public void setHomeCountry(String homeCountry) {
        this.homeCountry = homeCountry;
    }

    public String getHomeRegion() {
        return homeRegion;
    }

    public void setHomeRegion(String homeRegion) {
        this.homeRegion = homeRegion;
    }

    public String getHomeLocality() {
        return homeLocality;
    }

    public void setHomeLocality(String homeLocality) {
        this.homeLocality = homeLocality;
    }

    public String getHomeStreetAddress() {
        return homeStreetAddress;
    }

    public void setHomeStreetAddress(String homeStreetAddress) {
        this.homeStreetAddress = homeStreetAddress;
    }

    public String getHomeAddressFormatted() {
        return homeAddressFormatted;
    }

    public void setHomeAddressFormatted(String homeAddressFormatted) {
        this.homeAddressFormatted = homeAddressFormatted;
    }

    public String getHomeEmail() {
        return homeEmail;
    }

    public void setHomeEmail(String homeEmail) {
        this.homeEmail = homeEmail;
    }

    public String getHomePhoneNumber() {
        return homePhoneNumber;
    }

    public void setHomePhoneNumber(String homePhoneNumber) {
        this.homePhoneNumber = homePhoneNumber;
    }

    public String getHomePostalCode() {
        return homePostalCode;
    }

    public void setHomePostalCode(String homePostalCode) {
        this.homePostalCode = homePostalCode;
    }

    public String getHomeFax() {
        return homeFax;
    }

    public void setHomeFax(String homeFax) {
        this.homeFax = homeFax;
    }

    public String getEmployeeNumber() {
        return employeeNumber;
    }

    public void setEmployeeNumber(String employeeNumber) {
        this.employeeNumber = employeeNumber;
    }

    public String getCostCenter() {
        return costCenter;
    }

    public void setCostCenter(String costCenter) {
        this.costCenter = costCenter;
    }

    public String getOrganization() {
        return organization;
    }

    public void setOrganization(String organization) {
        this.organization = organization;
    }

    public String getDivision() {
        return division;
    }

    public void setDivision(String division) {
        this.division = division;
    }

    public String getDepartmentId() {
        return departmentId;
    }

    public void setDepartmentId(String departmentId) {
        this.departmentId = departmentId;
    }

    public String getDepartment() {
        return department;
    }

    public void setDepartment(String department) {
        this.department = department;
    }

    public String getJobTitle() {
        return jobTitle;
    }

    public void setJobTitle(String jobTitle) {
        this.jobTitle = jobTitle;
    }

    public String getJobLevel() {
        return jobLevel;
    }

    public void setJobLevel(String jobLevel) {
        this.jobLevel = jobLevel;
    }

    public String getManagerId() {
        return managerId;
    }

    public void setManagerId(String managerId) {
        this.managerId = managerId;
    }

    public String getManager() {
        return manager;
    }

    public void setManager(String manager) {
        this.manager = manager;
    }

    public String getAssistantId() {
        return assistantId;
    }

    public void setAssistantId(String assistantId) {
        this.assistantId = assistantId;
    }

    public String getAssistant() {
        return assistant;
    }

    public void setAssistant(String assistant) {
        this.assistant = assistant;
    }

    public String getEntryDate() {
        return entryDate;
    }

    public void setEntryDate(String entryDate) {
        this.entryDate = entryDate;
    }

    public String getQuitDate() {
        return quitDate;
    }

    public void setQuitDate(String quitDate) {
        this.quitDate = quitDate;
    }

    public String getExtraAttribute() {
        return extraAttribute;
    }

    public void setExtraAttribute(String extraAttribute) {
        this.extraAttribute = extraAttribute;
    }

    public String getExtraAttributeName() {
        return extraAttributeName;
    }

    public void setExtraAttributeName(String extraAttributeName) {
        this.extraAttributeName = extraAttributeName;
    }

    public String getExtraAttributeValue() {
        return extraAttributeValue;
    }

    public void setExtraAttributeValue(String extraAttributeValue) {
        this.extraAttributeValue = extraAttributeValue;
    }

    public HashMap<String, String> getExtraAttributeMap() {
        return extraAttributeMap;
    }

    public void setExtraAttributeMap(HashMap<String, String> extraAttributeMap) {
        this.extraAttributeMap = extraAttributeMap;
    }

    public int getOnline() {
        return online;
    }

    public void setOnline(int online) {
        this.online = online;
    }

    public String getLdapDn() {
        return ldapDn;
    }

    public void setLdapDn(String ldapDn) {
        this.ldapDn = ldapDn;
    }

    public String getLastLoginIp() {
        return lastLoginIp;
    }

    public void setLastLoginIp(String lastLoginIp) {
        this.lastLoginIp = lastLoginIp;
    }

    public Integer getLoginCount() {
        return loginCount;
    }

    public void setLoginCount(Integer loginCount) {
        this.loginCount = loginCount;
    }

    public int getGridList() {
        return gridList;
    }

    public void setGridList(int gridList) {
        this.gridList = gridList;
    }

    public String getDefineIm() {
        return defineIm;
    }

    public void setDefineIm(String defineIm) {
        this.defineIm = defineIm;
    }

    public int getWeixinFollow() {
        return weixinFollow;
    }

    public void setWeixinFollow(int weixinFollow) {
        this.weixinFollow = weixinFollow;
    }

    public int getStatus() {
        return status;
    }

    public void setStatus(int status) {
        this.status = status;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    public String getModifiedBy() {
        return modifiedBy;
    }

    public void setModifiedBy(String modifiedBy) {
        this.modifiedBy = modifiedBy;
    }

    public Date getPasswordLastSetTime() {
        return passwordLastSetTime;
    }

    public void setPasswordLastSetTime(Date passwordLastSetTime) {
        this.passwordLastSetTime = passwordLastSetTime;
    }

    public Date getBadPasswordTime() {
        return badPasswordTime;
    }

    public void setBadPasswordTime(Date badPasswordTime) {
        this.badPasswordTime = badPasswordTime;
    }

    public Date getUnLockTime() {
        return unLockTime;
    }

    public void setUnLockTime(Date unLockTime) {
        this.unLockTime = unLockTime;
    }

    public Date getLastLoginTime() {
        return lastLoginTime;
    }

    public void setLastLoginTime(Date lastLoginTime) {
        this.lastLoginTime = lastLoginTime;
    }

    public Date getLastLogoffTime() {
        return lastLogoffTime;
    }

    public void setLastLogoffTime(Date lastLogoffTime) {
        this.lastLogoffTime = lastLogoffTime;
    }

    public Date getCreatedDate() {
        return createdDate;
    }

    public void setCreatedDate(Date createdDate) {
        this.createdDate = createdDate;
    }

    public Date getModifiedDate() {
        return modifiedDate;
    }

    public void setModifiedDate(Date modifiedDate) {
        this.modifiedDate = modifiedDate;
    }

    public String getTheme() {
        return theme;
    }

    public void setTheme(String theme) {
        this.theme = theme;
    }

    public String getUserState() {
        return userState;
    }

    public void setUserState(String userState) {
        this.userState = userState;
    }

    public List<Organizations> getDepts() {
        return depts;
    }

    public void setDepts(List<Organizations> depts) {
        this.depts = depts;
    }

    public String getInstId() {
        return instId;
    }

    public void setInstId(String instId) {
        this.instId = instId;
    }

    public String getOrgId() {
        return orgId;
    }

    public void setOrgId(String orgId) {
        this.orgId = orgId;
    }

    public String getInstName() {
        return instName;
    }

    public void setInstName(String instName) {
        this.instName = instName;
    }

    public String getRegionHistory() {
        return regionHistory;
    }

    public void setRegionHistory(String regionHistory) {
        this.regionHistory = regionHistory;
    }

    public String getPasswordHistory() {
        return passwordHistory;
    }

    public void setPasswordHistory(String passwordHistory) {
        this.passwordHistory = passwordHistory;
    }

    public String getSyncId() {
        return syncId;
    }

    public void setSyncId(String syncId) {
        this.syncId = syncId;
    }

    public String getSyncName() {
        return syncName;
    }

    public void setSyncName(String syncName) {
        this.syncName = syncName;
    }

    public String getOriginId() {
        return originId;
    }

    public void setOriginId(String originId) {
        this.originId = originId;
    }

    public String getOriginId2() {
        return originId2;
    }

    public void setOriginId2(String originId2) {
        this.originId2 = originId2;
    }

    public void trans() {
        this.setPassword("");
        this.setDecipherable("");
        this.transPictureBase64();
    }

    public void clearPassword() {
        this.setPassword(null);
        this.setDecipherable(null);
    }

    @Override
    public String toString() {
        StringBuilder builder = new StringBuilder();
        builder.append("UserInfo [id=");
        builder.append(id);
        builder.append(", username=");
        builder.append(username);
        builder.append(", sharedSecret=");
        builder.append(mask(sharedSecret));
        builder.append(", sharedCounter=");
        builder.append(sharedCounter);
        builder.append(", userType=");
        builder.append(userType);
        builder.append(", userState=");
        builder.append(userState);
        builder.append(", windowsAccount=");
        builder.append(windowsAccount);
        builder.append(", displayName=");
        builder.append(displayName);
        builder.append(", nickName=");
        builder.append(nickName);
        builder.append(", nameZhSpell=");
        builder.append(nameZhSpell);
        builder.append(", nameZhShortSpell=");
        builder.append(nameZhShortSpell);
        builder.append(", givenName=");
        builder.append(givenName);
        builder.append(", middleName=");
        builder.append(middleName);
        builder.append(", familyName=");
        builder.append(familyName);
        builder.append(", honorificPrefix=");
        builder.append(honorificPrefix);
        builder.append(", honorificSuffix=");
        builder.append(honorificSuffix);
        builder.append(", formattedName=");
        builder.append(formattedName);
        builder.append(", married=");
        builder.append(married);
        builder.append(", gender=");
        builder.append(gender);
        builder.append(", birthDate=");
        builder.append(birthDate);
        builder.append(", idType=");
        builder.append(idType);
        builder.append(", idCardNo=");
        builder.append(idCardNo);
        builder.append(", webSite=");
        builder.append(webSite);
        builder.append(", startWorkDate=");
        builder.append(startWorkDate);
        builder.append(", authnType=");
        builder.append(authnType);
        builder.append(", email=");
        builder.append(email);
        builder.append(", emailVerified=");
        builder.append(emailVerified);
        builder.append(", mobile=");
        builder.append(mobile);
        builder.append(", mobileVerified=");
        builder.append(mobileVerified);
        builder.append(", passwordQuestion=");
        builder.append(passwordQuestion);
        builder.append(", passwordAnswer=");
        builder.append(mask(passwordAnswer));
        builder.append(", appLoginAuthnType=");
        builder.append(appLoginAuthnType);
        builder.append(", appLoginPassword=");
        builder.append(mask(appLoginPassword));
        builder.append(", protectedApps=");
        builder.append(protectedApps);
        builder.append(", protectedAppsMap=");
        builder.append(protectedAppsMap);
        builder.append(", passwordLastSetTime=");
        builder.append(passwordLastSetTime);
        builder.append(", badPasswordCount=");
        builder.append(badPasswordCount);
        builder.append(", badPasswordTime=");
        builder.append(badPasswordTime);
        builder.append(", unLockTime=");
        builder.append(unLockTime);
        builder.append(", isLocked=");
        builder.append(isLocked);
        builder.append(", lastLoginTime=");
        builder.append(lastLoginTime);
        builder.append(", lastLoginIp=");
        builder.append(lastLoginIp);
        builder.append(", lastLogoffTime=");
        builder.append(lastLogoffTime);
        builder.append(", passwordSetType=");
        builder.append(passwordSetType);
        builder.append(", loginCount=");
        builder.append(loginCount);
        builder.append(", locale=");
        builder.append(locale);
        builder.append(", timeZone=");
        builder.append(timeZone);
        builder.append(", preferredLanguage=");
        builder.append(preferredLanguage);
        builder.append(", workCountry=");
        builder.append(workCountry);
        builder.append(", workRegion=");
        builder.append(workRegion);
        builder.append(", workLocality=");
        builder.append(workLocality);
        builder.append(", workStreetAddress=");
        builder.append(workStreetAddress);
        builder.append(", workAddressFormatted=");
        builder.append(workAddressFormatted);
        builder.append(", workEmail=");
        builder.append(workEmail);
        builder.append(", workPhoneNumber=");
        builder.append(workPhoneNumber);
        builder.append(", workPostalCode=");
        builder.append(workPostalCode);
        builder.append(", workFax=");
        builder.append(workFax);
        builder.append(", workOfficeName=");
        builder.append(workOfficeName);
        builder.append(", homeCountry=");
        builder.append(homeCountry);
        builder.append(", homeRegion=");
        builder.append(homeRegion);
        builder.append(", homeLocality=");
        builder.append(homeLocality);
        builder.append(", homeStreetAddress=");
        builder.append(homeStreetAddress);
        builder.append(", homeAddressFormatted=");
        builder.append(homeAddressFormatted);
        builder.append(", homeEmail=");
        builder.append(homeEmail);
        builder.append(", homePhoneNumber=");
        builder.append(homePhoneNumber);
        builder.append(", homePostalCode=");
        builder.append(homePostalCode);
        builder.append(", homeFax=");
        builder.append(homeFax);
        builder.append(", employeeNumber=");
        builder.append(employeeNumber);
        builder.append(", costCenter=");
        builder.append(costCenter);
        builder.append(", organization=");
        builder.append(organization);
        builder.append(", division=");
        builder.append(division);
        builder.append(", departmentId=");
        builder.append(departmentId);
        builder.append(", department=");
        builder.append(department);
        builder.append(", jobTitle=");
        builder.append(jobTitle);
        builder.append(", jobLevel=");
        builder.append(jobLevel);
        builder.append(", managerId=");
        builder.append(managerId);
        builder.append(", manager=");
        builder.append(manager);
        builder.append(", assistantId=");
        builder.append(assistantId);
        builder.append(", assistant=");
        builder.append(assistant);
        builder.append(", entryDate=");
        builder.append(entryDate);
        builder.append(", quitDate=");
        builder.append(quitDate);
        builder.append(", defineIm=");
        builder.append(defineIm);
        builder.append(", weixinFollow=");
        builder.append(weixinFollow);
        builder.append(", theme=");
        builder.append(theme);
        builder.append(", extraAttribute=");
        builder.append(extraAttribute);
        builder.append(", extraAttributeName=");
        builder.append(extraAttributeName);
        builder.append(", extraAttributeValue=");
        builder.append(extraAttributeValue);
        builder.append(", extraAttributeMap=");
        builder.append(extraAttributeMap);
        builder.append(", online=");
        builder.append(online);
        builder.append(", ldapDn=");
        builder.append(ldapDn);
        builder.append(", gridList=");
        builder.append(gridList);
        builder.append(", createdBy=");
        builder.append(createdBy);
        builder.append(", createdDate=");
        builder.append(createdDate);
        builder.append(", modifiedBy=");
        builder.append(modifiedBy);
        builder.append(", modifiedDate=");
        builder.append(modifiedDate);
        builder.append(", status=");
        builder.append(status);
        builder.append(", description=");
        builder.append(description);
        builder.append("]");
        return builder.toString();
    }

    private static String mask(String value) {
        return StringUtils.isBlank(value) ? value : "********";
    }

    public static class ONLINE {
        public static final int ONLINE = 1;
        public static final int OFFLINE = 0;
    }

    public static class MARRIED {
        public static final int UNKNOWN = 0;
        public static final int SINGLE = 1;
        public static final int MARRIED = 2;
        public static final int DIVORCE = 3;
        public static final int WIDOWED = 4;

    }

    public static class GENDER {
        public static final int UNKNOWN = 0;
        public static final int FEMALE = 1;
        public static final int MALE = 2;
    }

    public static class IDTYPE {
        public static final int UNKNOWN = 0;
        public static final int IDCARD = 1;
        public static final int PASSPORT = 2;
        public static final int STUDENTCARD = 3;
        public static final int MILITARYCARD = 4;
    }

    public static class AUTHNTYPE {
        public static final int NORMAL = 1;
        public static final int MOBILE = 2;
        public static final int SMS = 3;
        public static final int EMAIL = 4;

        public static final int TIMEBASED_OPT = 5;

        public static final int COUNTERBASED_OPT = 6;

        public static final int HOTP_OPT = 7;

        public static final int RSA_OPT = 8;
        public static final int CERTIFICATE = 9;
        public static final int USBKEY = 10;

    }

    public static class EMPLOYMENTSTATUS {
        public static final int ACTIVE = 1;
        public static final int WITHDRAWN = 2;
        public static final int INACTIVE = 3;
        public static final int RETIREE = 4;

    }

}
