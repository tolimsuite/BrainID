package cn.tolim.brainid.sso.directory;

public record DirectoryUser(
        String username,
        String displayName,
        String familyName,
        String givenName,
        String email,
        String mobile,
        String telephoneNumber,
        String employeeNumber,
        String title,
        String department,
        String organization,
        String password,
        int status) {
}