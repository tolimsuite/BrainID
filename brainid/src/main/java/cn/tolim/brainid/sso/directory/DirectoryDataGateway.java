package cn.tolim.brainid.sso.directory;

import java.util.List;
import java.util.Optional;

// Write operations go through the communal services so LDAP and the management APIs share business rules.
public interface DirectoryDataGateway {

    Optional<DirectoryUser> findUser(String username);

    void createUser(DirectoryUser user, String clearPassword);

    void updateUser(DirectoryUser user);

    void changePassword(String username, String oldPassword, String newPassword);

    void renameUser(String currentUsername, String newUsername);

    void setUserStatus(String username, int status);

    void deleteUser(String username);

    Optional<DirectoryGroup> findGroup(String code);

    void createGroup(DirectoryGroup group);

    void updateGroupDescription(String code, String description);

    void renameGroup(String code, String newCode);

    void replaceGroupMembers(String code, List<String> memberUsernames);

    void deleteGroup(String code);

    Optional<DirectoryOrganization> findOrganization(String code);

    void createOrganization(DirectoryOrganization organization);

    void updateOrganizationDescription(String code, String description);

    void moveOrganization(String code, String parentCode);

    void renameOrganization(String code, String newCode);

    void deleteOrganization(String code);
}