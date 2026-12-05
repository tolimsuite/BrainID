package cn.tolim.brainid.communal.core.config;

import cn.tolim.brainid.communal.core.error.ValidationException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

import java.util.Locale;
import java.util.Set;

@Configuration
public class EditionConfig {

    private static final Set<String> EDITIONS =
            Set.of("community", "commercial", "enterprise");

    private final String edition;

    public EditionConfig(@Value("${brainid.edition:community}") String edition) {
        String normalized = edition.trim().toLowerCase(Locale.ROOT);
        if (!EDITIONS.contains(normalized)) {
            throw new IllegalStateException(
                    "brainid.edition must be one of community, commercial, enterprise but was "
                            + edition);
        }
        this.edition = normalized;
    }

    public String getEdition() {
        return edition;
    }

    public boolean isCommunity() {
        return "community".equals(edition);
    }

    public boolean isCommercial() {
        return "commercial".equals(edition);
    }

    public boolean isEnterprise() {
        return "enterprise".equals(edition);
    }

    public void requireEnterprise(String feature) {
        if (!isEnterprise()) {
            throw new ValidationException("EDITION_NOT_LICENSED",
                    feature + " requires the enterprise edition");
        }
    }
}