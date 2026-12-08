package cn.tolim.brainid.synchronizer.core.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import cn.tolim.brainid.communal.core.error.DomainException;
import cn.tolim.brainid.synchronizer.core.model.DirectoryPage;
import cn.tolim.brainid.synchronizer.core.model.DirectoryUser;
import cn.tolim.brainid.synchronizer.core.model.SyncFailure;
import cn.tolim.brainid.synchronizer.core.model.SyncResult;
import cn.tolim.brainid.synchronizer.core.provisioning.DirectoryProvisioner;
import cn.tolim.brainid.synchronizer.core.source.DirectorySource;

public final class DirectorySyncService {

    public SyncResult sync(DirectorySource source, DirectoryProvisioner provisioner) {
        if (source == null) {
            throw new IllegalArgumentException("source must not be null");
        }
        if (provisioner == null) {
            throw new IllegalArgumentException("provisioner must not be null");
        }
        String provider = source.provider();
        Set<String> seenCursors = new HashSet<>();
        List<SyncFailure> failures = new ArrayList<>();
        int scanned = 0;
        int provisioned = 0;
        int skipped = 0;
        String cursor = null;
        while (true) {
            DirectoryPage page = source.fetch(cursor);
            for (DirectoryUser user : page.users()) {
                scanned++;
                if (!user.active()
                        || provisioner.findAccount(user.profile().identity()).isPresent()) {
                    skipped++;
                    continue;
                }
                // A rejected user is reported in the result; the rest of the directory keeps syncing.
                try {
                    provisioner.provision(user.profile());
                    provisioned++;
                } catch (DomainException e) {
                    failures.add(new SyncFailure(
                            provider,
                            user.profile().identity().externalId(),
                            e.getCode(),
                            e.getMessage()));
                }
            }
            String nextCursor = page.nextCursor();
            if (nextCursor == null) {
                break;
            }
            if (!seenCursors.add(nextCursor)) {
                throw new IllegalStateException("directory source returned a repeated cursor");
            }
            cursor = nextCursor;
        }
        return new SyncResult(scanned, provisioned, skipped, failures);
    }
}