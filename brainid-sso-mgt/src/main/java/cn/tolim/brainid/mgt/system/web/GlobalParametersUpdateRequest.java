package cn.tolim.brainid.mgt.system.web;

public record GlobalParametersUpdateRequest(
        Boolean recoverPasswordEnabled,
        Boolean passwordLoginEnabled,
        Boolean phoneLoginEnabled,
        Boolean emailLoginEnabled) {
}