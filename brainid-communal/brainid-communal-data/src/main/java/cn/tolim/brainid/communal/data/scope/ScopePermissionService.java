package cn.tolim.brainid.communal.data.scope;

import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
public class ScopePermissionService {

    private final ScopePermissionRepository scopePermissionRepository;

    public ScopePermissionService(ScopePermissionRepository scopePermissionRepository) {
        this.scopePermissionRepository = scopePermissionRepository;
    }

    public Set<String> permissions(String instId, String appId, Collection<String> scopes) {
        // A token without scopes must not pick up permissions mapped for the whole application.
        if (scopes == null || scopes.isEmpty()) {
            return Set.of();
        }
        List<ScopePermission> mappings =
                scopePermissionRepository.findByAppAndScopes(instId, appId, scopes);
        Set<String> permissionCodes = new LinkedHashSet<>();
        for (ScopePermission mapping : mappings) {
            permissionCodes.add(mapping.permissionCode());
        }
        return permissionCodes;
    }
}