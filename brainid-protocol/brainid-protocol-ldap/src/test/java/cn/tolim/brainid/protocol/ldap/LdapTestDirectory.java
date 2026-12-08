package cn.tolim.brainid.protocol.ldap;

import java.util.ArrayList;
import java.util.List;

import com.unboundid.ldap.listener.InMemoryDirectoryServer;
import com.unboundid.ldap.listener.InMemoryDirectoryServerConfig;
import com.unboundid.ldap.sdk.Attribute;
import com.unboundid.ldap.sdk.Entry;
import com.unboundid.ldap.sdk.LDAPException;

public final class LdapTestDirectory implements AutoCloseable {

    public static final String BASE_DN = "dc=example,dc=com";
    public static final String SERVICE_DN = "cn=Directory Manager";
    public static final String SERVICE_PASSWORD = "manager-password";

    private final InMemoryDirectoryServer server;

    private LdapTestDirectory(InMemoryDirectoryServer server) {
        this.server = server;
    }

    public static LdapTestDirectory start() {
        try {
            InMemoryDirectoryServerConfig config = new InMemoryDirectoryServerConfig(BASE_DN);
            // Schema validation is disabled so tests can model vendor-specific status attributes.
            config.setSchema(null);
            config.addAdditionalBindCredentials(SERVICE_DN, SERVICE_PASSWORD);
            InMemoryDirectoryServer server = new InMemoryDirectoryServer(config);
            server.startListening();
            server.add(new Entry(
                    BASE_DN,
                    new Attribute("objectClass", "top", "domain"),
                    new Attribute("dc", "example")));
            return new LdapTestDirectory(server);
        } catch (LDAPException e) {
            throw new IllegalStateException("in-memory directory server could not be started", e);
        }
    }

    public String url() {
        return "ldap://127.0.0.1:" + server.getListenPort();
    }

    public void addUser(String uid, String cn, String mail, String mobile, String password,
            Attribute... extraAttributes) {
        List<Attribute> attributes = new ArrayList<>();
        attributes.add(
                new Attribute("objectClass", "top", "person", "organizationalPerson", "inetOrgPerson"));
        attributes.add(new Attribute("uid", uid));
        attributes.add(new Attribute("cn", cn));
        attributes.add(new Attribute("sn", cn));
        attributes.add(new Attribute("userPassword", password));
        if (mail != null) {
            attributes.add(new Attribute("mail", mail));
        }
        if (mobile != null) {
            attributes.add(new Attribute("mobile", mobile));
        }
        attributes.addAll(List.of(extraAttributes));
        addEntry("uid=" + uid + "," + BASE_DN, attributes);
    }

    public void addOrganizationalUnit(String name) {
        addEntry("ou=" + name + "," + BASE_DN,
                List.of(new Attribute("objectClass", "organizationalUnit"), new Attribute("ou", name)));
    }

    public void addUserAt(String dn, String uid, String password) {
        addEntry(dn, List.of(
                new Attribute("objectClass", "top", "person", "organizationalPerson", "inetOrgPerson"),
                new Attribute("uid", uid),
                new Attribute("cn", uid),
                new Attribute("sn", uid),
                new Attribute("userPassword", password)));
    }

    public void addEntry(String dn, Attribute... attributes) {
        addEntry(dn, List.of(attributes));
    }

    private void addEntry(String dn, List<Attribute> attributes) {
        try {
            server.add(dn, attributes);
        } catch (LDAPException e) {
            throw new IllegalStateException("test entry could not be added: " + dn, e);
        }
    }

    @Override
    public void close() {
        server.shutDown(true);
    }
}