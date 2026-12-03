package cn.tolim.brainid.mgpt.identity;

public record UserChangePasswordRequest(
        String id,
        String userId,
        String username,
        String email,
        String mobile,
        String windowsAccount,
        String employeeNumber,
        String displayName,
        String oldPassword,
        String password,
        String confirmPassword,
        String decipherable) {
}
