package cn.tolim.brainid.sso.directory;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

// TLS stays off until a deployment supplies a keystore, so plain LDAP keeps working out of the box.
@ConfigurationProperties(prefix = "brainid.directory.tls")
public record DirectoryTlsProperties(
        @DefaultValue("false") boolean enabled,
        @DefaultValue("1636") int port,
        @DefaultValue("") String keystore,
        @DefaultValue("") String keystorePassword,
        @DefaultValue("JKS") String keystoreType,
        @DefaultValue("true") boolean startTls) {
}