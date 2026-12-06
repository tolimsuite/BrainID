package cn.tolim.brainid.sso.directory;

// The DN layout is the stable contract LDAP clients address, so writes decode it the same way reads encode it.
public sealed interface DirectoryDn {

    record User(String username) implements DirectoryDn {
    }

    record Group(String code) implements DirectoryDn {
    }

    record Organization(String code) implements DirectoryDn {
    }
}