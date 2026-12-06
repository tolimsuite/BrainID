package cn.tolim.brainid.sso.directory;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;

@Component
public class DirectoryStatusService {

    private final boolean enabled;
    private final int port;
    private final String baseDn;
    private final AtomicReference<DirectoryRefresh> refresh =
            new AtomicReference<>(DirectoryRefresh.empty());

    public DirectoryStatusService(
            @Value("${brainid.directory.enabled:false}") boolean enabled,
            @Value("${brainid.directory.port:1389}") int port,
            @Value("${brainid.directory.base-dn:dc=brainid,dc=local}") String baseDn) {
        this.enabled = enabled;
        this.port = port;
        this.baseDn = baseDn;
    }

    public DirectoryStatus status() {
        DirectoryRefresh current = refresh.get();
        return new DirectoryStatus(enabled, port, baseDn,
                current.userCount(), current.groupCount(), current.lastRefresh());
    }

    void refreshed(int userCount, int groupCount, Instant lastRefresh) {
        refresh.set(new DirectoryRefresh(userCount, groupCount, lastRefresh));
    }

    private record DirectoryRefresh(int userCount, int groupCount, Instant lastRefresh) {

        static DirectoryRefresh empty() {
            return new DirectoryRefresh(0, 0, null);
        }
    }
}