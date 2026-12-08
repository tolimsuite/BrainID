package cn.tolim.brainid.protocol.oauth2.oidc;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import org.springframework.security.oauth2.core.oidc.OidcScopes;
import org.springframework.security.oauth2.core.oidc.StandardClaimNames;

final class OidcClaimScopes {

    private static final Set<String> IDENTIFIER_CLAIMS = Set.of(
            StandardClaimNames.SUB, "account_id", "tenant_id");

    private static final Set<String> PROFILE_CLAIMS = Set.of(
            StandardClaimNames.NAME,
            StandardClaimNames.FAMILY_NAME,
            StandardClaimNames.GIVEN_NAME,
            StandardClaimNames.MIDDLE_NAME,
            StandardClaimNames.NICKNAME,
            StandardClaimNames.PREFERRED_USERNAME,
            StandardClaimNames.PROFILE,
            StandardClaimNames.PICTURE,
            StandardClaimNames.WEBSITE,
            StandardClaimNames.GENDER,
            StandardClaimNames.BIRTHDATE,
            StandardClaimNames.ZONEINFO,
            StandardClaimNames.LOCALE,
            StandardClaimNames.UPDATED_AT);

    private static final Set<String> EMAIL_CLAIMS = Set.of(
            StandardClaimNames.EMAIL, StandardClaimNames.EMAIL_VERIFIED);

    private static final Set<String> PHONE_CLAIMS = Set.of(
            StandardClaimNames.PHONE_NUMBER, StandardClaimNames.PHONE_NUMBER_VERIFIED);

    private static final Set<String> ADDRESS_CLAIMS = Set.of(StandardClaimNames.ADDRESS);

    static Map<String, Object> filter(Map<String, Object> claims, Set<String> scopes) {
        Set<String> allowed = new HashSet<>(IDENTIFIER_CLAIMS);
        if (scopes.contains(OidcScopes.PROFILE)) {
            allowed.addAll(PROFILE_CLAIMS);
        }
        if (scopes.contains(OidcScopes.EMAIL)) {
            allowed.addAll(EMAIL_CLAIMS);
        }
        if (scopes.contains(OidcScopes.PHONE)) {
            allowed.addAll(PHONE_CLAIMS);
        }
        if (scopes.contains(OidcScopes.ADDRESS)) {
            allowed.addAll(ADDRESS_CLAIMS);
        }
        Map<String, Object> filtered = new LinkedHashMap<>();
        claims.forEach((name, value) -> {
            if (allowed.contains(name)) {
                filtered.put(name, value);
            }
        });
        return filtered;
    }

    private OidcClaimScopes() {
    }
}