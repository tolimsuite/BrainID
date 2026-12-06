package cn.tolim.brainid.sso.wsfed;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.apps.service.AppsSaml20DetailsService;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.jpa.query.Query;
import org.springframework.stereotype.Component;

@Component
public class WsFedRealmRegistry {

    private final AppsSaml20DetailsService saml20DetailsService;

    private final AppsService appsService;

    public WsFedRealmRegistry(AppsSaml20DetailsService saml20DetailsService,
                              AppsService appsService) {
        this.saml20DetailsService = saml20DetailsService;
        this.appsService = appsService;
    }

    public void verifyRegistered(String realm) {
        int samlMatches = saml20DetailsService.query(
                Query.builder().eq("entityId", realm)).size();
        requireSingleMatch(samlMatches);
        if (samlMatches == 1) {
            return;
        }
        int loginUrlMatches = appsService.query(
                Query.builder().eq("loginUrl", realm)).size();
        requireSingleMatch(loginUrlMatches);
        if (loginUrlMatches == 0) {
            throw new ValidationException("WSFED_REALM_UNKNOWN",
                    "wtrealm is not a registered application");
        }
    }

    private static void requireSingleMatch(int matches) {
        if (matches > 1) {
            throw new ValidationException("WSFED_REALM_AMBIGUOUS",
                    "wtrealm identifies more than one registered application");
        }
    }
}