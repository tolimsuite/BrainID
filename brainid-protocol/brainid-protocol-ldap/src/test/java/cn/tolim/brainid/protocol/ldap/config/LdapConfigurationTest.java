package cn.tolim.brainid.protocol.ldap.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import cn.tolim.brainid.protocol.ldap.auth.LdapAuthenticator;
import cn.tolim.brainid.protocol.ldap.connection.LdapConnectionFactory;
import cn.tolim.brainid.protocol.ldap.directory.LdapDirectoryClient;
import cn.tolim.brainid.synchronizer.core.source.DirectorySource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class LdapConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(LdapConfiguration.class);

    @Test
    void registersBeansWithoutConnectingToTheDirectory() {
        runner.withPropertyValues(
                        "brainid.ldap.urls[0]=ldap://127.0.0.1:1",
                        "brainid.ldap.bind-dn=cn=Directory Manager",
                        "brainid.ldap.bind-password=manager-password",
                        "brainid.ldap.base-dn=dc=example,dc=com")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context).hasSingleBean(LdapProperties.class);
                    assertThat(context).hasSingleBean(LdapConnectionFactory.class);
                    assertThat(context).hasSingleBean(LdapDirectoryClient.class);
                    assertThat(context).hasSingleBean(LdapAuthenticator.class);
                    LdapProperties properties = context.getBean(LdapProperties.class);
                    assertThat(properties.idAttribute()).isEqualTo("uid");
                    assertThat(properties.displayNameAttribute()).isEqualTo("cn");
                    assertThat(properties.emailAttribute()).isEqualTo("mail");
                    assertThat(properties.phoneAttribute()).isEqualTo("mobile");
                    assertThat(properties.activeAttribute()).isNull();
                    assertThat(properties.pageSize()).isEqualTo(100);
                    assertThat(properties.startTls()).isFalse();
                    DirectorySource source =
                            context.getBean("ldapDirectorySource", DirectorySource.class);
                    assertThat(source.provider()).isEqualTo("ldap");
                });
    }

    @Test
    void bindsCustomAttributeAndPagingSettings() {
        runner.withPropertyValues(
                        "brainid.ldap.urls[0]=ldap://127.0.0.1:1",
                        "brainid.ldap.bind-dn=cn=Directory Manager",
                        "brainid.ldap.bind-password=manager-password",
                        "brainid.ldap.base-dn=dc=example,dc=com",
                        "brainid.ldap.id-attribute=cn",
                        "brainid.ldap.display-name-attribute=displayName",
                        "brainid.ldap.email-attribute=mail",
                        "brainid.ldap.phone-attribute=telephoneNumber",
                        "brainid.ldap.active-attribute=employeeType",
                        "brainid.ldap.page-size=10",
                        "brainid.ldap.connect-timeout=1s",
                        "brainid.ldap.response-timeout=3s",
                        "brainid.ldap.pool-size=2")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    LdapProperties properties = context.getBean(LdapProperties.class);
                    assertThat(properties.idAttribute()).isEqualTo("cn");
                    assertThat(properties.displayNameAttribute()).isEqualTo("displayName");
                    assertThat(properties.phoneAttribute()).isEqualTo("telephoneNumber");
                    assertThat(properties.activeAttribute()).isEqualTo("employeeType");
                    assertThat(properties.pageSize()).isEqualTo(10);
                    assertThat(properties.connectTimeout()).isEqualTo(Duration.ofSeconds(1));
                    assertThat(properties.responseTimeout()).isEqualTo(Duration.ofSeconds(3));
                    assertThat(properties.poolSize()).isEqualTo(2);
                });
    }

    @Test
    void createsNoBeansWithoutDirectoryConfiguration() {
        runner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).doesNotHaveBean(LdapProperties.class);
            assertThat(context).doesNotHaveBean(LdapConnectionFactory.class);
            assertThat(context).doesNotHaveBean(LdapDirectoryClient.class);
            assertThat(context).doesNotHaveBean(LdapAuthenticator.class);
            assertThat(context).doesNotHaveBean("ldapDirectorySource");
        });
    }

    @Test
    void failsWhenRequiredConfigurationIsMissing() {
        runner.withPropertyValues("brainid.ldap.base-dn=dc=example,dc=com")
                .run(context -> assertThat(context).hasFailed());
    }
}