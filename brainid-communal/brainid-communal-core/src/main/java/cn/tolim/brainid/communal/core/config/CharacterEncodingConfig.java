package cn.tolim.brainid.communal.core.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

import java.io.UnsupportedEncodingException;

@Configuration
public class CharacterEncodingConfig {

    private static final Logger _logger = LoggerFactory.getLogger(CharacterEncodingConfig.class);

    @Value("${server.servlet.encoding.charset.from:UTF-8}")
    String fromCharSet;

    @Value("${server.servlet.encoding.charset:UTF-8}")
    String toCharSet;

    @Value("${server.servlet.encoding.enabled:false}")
    boolean encoding = false;

    public CharacterEncodingConfig() {

    }

    public String getFromCharSet() {
        return fromCharSet;
    }

    public void setFromCharSet(String fromCharSet) {
        this.fromCharSet = fromCharSet;
    }

    public String getToCharSet() {
        return toCharSet;
    }

    public void setToCharSet(String toCharSet) {
        this.toCharSet = toCharSet;
    }

    public boolean isEncoding() {
        return encoding;
    }

    public void setEncoding(boolean encoding) {
        this.encoding = encoding;
    }

    public String encoding(String encodingString) {
        if (!this.encoding || encodingString == null) {
            return encodingString;
        }

        try {
            return new String(encodingString.getBytes(this.fromCharSet), this.toCharSet);
        } catch (UnsupportedEncodingException e) {
            _logger.error("Unsupported charset conversion from {} to {}", this.fromCharSet, this.toCharSet, e);
            throw new IllegalStateException(
                    "Unsupported charset conversion from " + this.fromCharSet + " to " + this.toCharSet, e);
        }
    }

    @Override
    public String toString() {
        StringBuilder builder = new StringBuilder();
        builder.append("CharacterEncodingConfig [fromCharSet=");
        builder.append(fromCharSet);
        builder.append(", toCharSet=");
        builder.append(toCharSet);
        builder.append(", encoding=");
        builder.append(encoding);
        builder.append("]");
        return builder.toString();
    }

}
