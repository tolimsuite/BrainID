package cn.tolim.brainid.communal.data.account.entity;

import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.jpa.entity.JpaEntity;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.Date;

public class ChangePassword extends JpaEntity {

    private String id;
    private String userId;
    private String username;
    private String email;
    private String mobile;
    private String windowsAccount;
    private String employeeNumber;
    private String displayName;
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String oldPassword;
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String password;
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String confirmPassword;
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String decipherable;
    private String instId;
    private int passwordSetType;
    private Date passwordLastSetTime;

    public ChangePassword() {

    }

    public ChangePassword(String username, String password) {
        this.username = username;
        this.password = password;
    }

    public ChangePassword(UserInfo userInfo) {
        this.setId(userInfo.getId());
        this.setUserId(userInfo.getId());
        this.setUsername(userInfo.getUsername());
        this.setWindowsAccount(userInfo.getWindowsAccount());
        this.setMobile(userInfo.getMobile());
        this.setEmail(userInfo.getEmail());
        this.setEmployeeNumber(userInfo.getEmployeeNumber());
        this.setDecipherable(userInfo.getDecipherable());
        this.setPassword(userInfo.getPassword());
        this.setInstId(userInfo.getInstId());
    }

    public void clearPassword() {
        this.password = "";
        this.decipherable = "";
    }

    public String getId() {
        return id;
    }


    public void setId(String id) {
        this.id = id;
    }


    public String getUserId() {
        return userId;
    }


    public void setUserId(String uid) {
        this.userId = uid;
    }


    public String getUsername() {
        return username;
    }


    public void setUsername(String username) {
        this.username = username;
    }


    public String getOldPassword() {
        return oldPassword;
    }


    public void setOldPassword(String oldPassword) {
        this.oldPassword = oldPassword;
    }


    public String getPassword() {
        return password;
    }


    public void setPassword(String password) {
        this.password = password;
    }

    public String getConfirmPassword() {
        return confirmPassword;
    }

    public void setConfirmPassword(String confirmPassword) {
        this.confirmPassword = confirmPassword;
    }

    public String getDecipherable() {
        return decipherable;
    }


    public void setDecipherable(String decipherable) {
        this.decipherable = decipherable;
    }


    public String getMobile() {
        return mobile;
    }


    public void setMobile(String mobile) {
        this.mobile = mobile;
    }


    public String getDisplayName() {
        return displayName;
    }


    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }


    public String getEmail() {
        return email;
    }


    public void setEmail(String email) {
        this.email = email;
    }


    public String getWindowsAccount() {
        return windowsAccount;
    }


    public void setWindowsAccount(String windowsAccount) {
        this.windowsAccount = windowsAccount;
    }


    public String getEmployeeNumber() {
        return employeeNumber;
    }


    public void setEmployeeNumber(String employeeNumber) {
        this.employeeNumber = employeeNumber;
    }

    public String getInstId() {
        return instId;
    }

    public void setInstId(String instId) {
        this.instId = instId;
    }


    public int getPasswordSetType() {
        return passwordSetType;
    }


    public void setPasswordSetType(int passwordSetType) {
        this.passwordSetType = passwordSetType;
    }


    public Date getPasswordLastSetTime() {
        return passwordLastSetTime;
    }

    public void setPasswordLastSetTime(Date passwordLastSetTime) {
        this.passwordLastSetTime = passwordLastSetTime;
    }

    @Override
    public String toString() {
        StringBuilder builder = new StringBuilder();
        builder.append("ChangePassword [id=");
        builder.append(id);
        builder.append(", uid=");
        builder.append(userId);
        builder.append(", username=");
        builder.append(username);
        builder.append(", displayName=");
        builder.append(displayName);
        builder.append(", oldPassword=");
        builder.append(mask(oldPassword));
        builder.append(", password=");
        builder.append(mask(password));
        builder.append(", confirmPassword=");
        builder.append(mask(confirmPassword));
        builder.append(", decipherable=");
        builder.append(mask(decipherable));
        builder.append("]");
        return builder.toString();
    }

    private static String mask(String value) {
        return value == null || value.isBlank() ? value : "********";
    }

}
