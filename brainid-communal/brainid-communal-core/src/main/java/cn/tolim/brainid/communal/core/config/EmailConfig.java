package cn.tolim.brainid.communal.core.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

@Configuration
public class EmailConfig {

    @Value("${spring.mail.username}")
    private String username;

    @Value("${spring.mail.password}")
    private String password;

    @Value("${spring.mail.host}")
    private String smtpHost;

    @Value("${spring.mail.port:465}")
    private Integer port;

    @Value("${spring.mail.properties.ssl:false}")
    private boolean ssl;

    @Value("${spring.mail.properties.sender}")
    private String sender;

    public EmailConfig() {
    }

    public EmailConfig(String username, String password, String smtpHost, Integer port, boolean ssl, String sender) {
        super();
        this.username = username;
        this.password = password;
        this.smtpHost = smtpHost;
        this.port = port;
        this.ssl = ssl;
        this.sender = sender;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getSmtpHost() {
        return smtpHost;
    }

    public void setSmtpHost(String smtpHost) {
        this.smtpHost = smtpHost;
    }


    public String getSender() {
        return sender;
    }

    public void setSender(String sender) {
        this.sender = sender;
    }

    public Integer getPort() {
        return port;
    }

    public void setPort(Integer port) {
        this.port = port;
    }

    public boolean isSsl() {
        return ssl;
    }

    public void setSsl(boolean ssl) {
        this.ssl = ssl;
    }

    @Override
    public String toString() {
        StringBuilder builder = new StringBuilder();
        builder.append("EmailConfig [username=");
        builder.append(username);
        builder.append(", password=");
        builder.append(password);
        builder.append(", smtpHost=");
        builder.append(smtpHost);
        builder.append(", port=");
        builder.append(port);
        builder.append(", ssl=");
        builder.append(ssl);
        builder.append(", sender=");
        builder.append(sender);
        builder.append("]");
        return builder.toString();
    }

}
