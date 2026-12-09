package cn.tolim.brainid.mgt.system.web;

public record CaptchaSettingsView(
        boolean adminLogin,
        boolean passwordLogin,
        boolean phoneLogin,
        boolean emailLogin,
        boolean recoverPassword,
        boolean bindPhone,
        boolean securityVerify,
        boolean changePhone,
        boolean changeEmail) {
}