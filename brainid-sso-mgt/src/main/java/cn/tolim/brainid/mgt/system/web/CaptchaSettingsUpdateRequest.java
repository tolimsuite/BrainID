package cn.tolim.brainid.mgt.system.web;

public record CaptchaSettingsUpdateRequest(
        Boolean adminLogin,
        Boolean passwordLogin,
        Boolean phoneLogin,
        Boolean emailLogin,
        Boolean recoverPassword,
        Boolean bindPhone,
        Boolean securityVerify,
        Boolean changePhone,
        Boolean changeEmail) {
}