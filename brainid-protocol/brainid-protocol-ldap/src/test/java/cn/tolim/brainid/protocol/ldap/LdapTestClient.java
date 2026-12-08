package cn.tolim.brainid.protocol.ldap;

import cn.tolim.brainid.protocol.ldap.auth.LdapAuthenticator;
import cn.tolim.brainid.protocol.ldap.config.LdapProperties;
import cn.tolim.brainid.protocol.ldap.connection.LdapConnectionFactory;
import cn.tolim.brainid.protocol.ldap.directory.LdapDirectoryClient;
import cn.tolim.brainid.protocol.ldap.directory.LdapDirectorySource;
import cn.tolim.brainid.protocol.ldap.directory.SdkLdapDirectoryClient;

public final class LdapTestClient implements AutoCloseable {

    private final LdapProperties properties;
    private final LdapConnectionFactory connectionFactory;
    private final LdapDirectoryClient directoryClient;

    public LdapTestClient(LdapProperties properties) {
        this.properties = properties;
        this.connectionFactory = new LdapConnectionFactory(properties);
        this.directoryClient = new SdkLdapDirectoryClient(connectionFactory, properties.baseDn());
    }

    public LdapConnectionFactory connectionFactory() {
        return connectionFactory;
    }

    public LdapAuthenticator authenticator() {
        return new LdapAuthenticator(properties, directoryClient, connectionFactory);
    }

    public LdapDirectorySource directorySource() {
        return new LdapDirectorySource(properties, directoryClient);
    }

    @Override
    public void close() {
        connectionFactory.close();
    }
}