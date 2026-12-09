package cn.tolim.brainid.mgt.system.web;

public record GlobalParametersView(
        boolean recoverPasswordEnabled,
        boolean passwordLoginEnabled,
        boolean phoneLoginEnabled,
        boolean emailLoginEnabled) {
}