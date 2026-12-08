package cn.tolim.brainid.protocol.ldap.config;

import cn.tolim.brainid.protocol.ldap.auth.LdapAuthenticator;
import cn.tolim.brainid.protocol.ldap.connection.LdapConnectionFactory;
import cn.tolim.brainid.protocol.ldap.directory.LdapDirectoryClient;
import cn.tolim.brainid.protocol.ldap.directory.LdapDirectorySource;
import cn.tolim.brainid.protocol.ldap.directory.SdkLdapDirectoryClient;
import cn.tolim.brainid.synchronizer.core.source.DirectorySource;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(prefix = "brainid.ldap", name = "base-dn")
@EnableConfigurationProperties(LdapProperties.class)
public class LdapConfiguration {

    @Bean(destroyMethod = "close")
    public LdapConnectionFactory ldapConnectionFactory(LdapProperties properties) {
        return new LdapConnectionFactory(properties);
    }

    @Bean
    public LdapDirectoryClient ldapDirectoryClient(
            LdapConnectionFactory ldapConnectionFactory, LdapProperties properties) {
        return new SdkLdapDirectoryClient(ldapConnectionFactory, properties.baseDn());
    }

    @Bean
    public LdapAuthenticator ldapAuthenticator(
            LdapProperties properties,
            LdapDirectoryClient ldapDirectoryClient,
            LdapConnectionFactory ldapConnectionFactory) {
        return new LdapAuthenticator(properties, ldapDirectoryClient, ldapConnectionFactory);
    }

    @Bean
    public DirectorySource ldapDirectorySource(
            LdapProperties properties, LdapDirectoryClient ldapDirectoryClient) {
        return new LdapDirectorySource(properties, ldapDirectoryClient);
    }
}