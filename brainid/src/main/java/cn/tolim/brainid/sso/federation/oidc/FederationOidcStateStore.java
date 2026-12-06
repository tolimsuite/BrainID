package cn.tolim.brainid.sso.federation.oidc;

import cn.tolim.brainid.communal.datasource.cache.contract.MomentaryService;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class FederationOidcStateStore {

    private static final String SCOPE = "federation_oidc";

    private final MomentaryService momentaryService;

    public FederationOidcStateStore(MomentaryService momentaryService) {
        this.momentaryService = momentaryService;
    }

    public void save(String state, FederationOidcPending pending) {
        momentaryService.put(SCOPE, state, pending);
    }

    public Optional<FederationOidcPending> consume(String state) {
        Object stored = momentaryService.remove(SCOPE, state);
        return stored instanceof FederationOidcPending pending
                ? Optional.of(pending) : Optional.empty();
    }
}