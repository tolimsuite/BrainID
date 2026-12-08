package cn.tolim.brainid.synchronizer.feishu.source;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import cn.tolim.brainid.core.identity.external.ExternalIdentityProfile;
import cn.tolim.brainid.synchronizer.core.model.DirectoryPage;
import cn.tolim.brainid.synchronizer.core.model.DirectoryUser;
import cn.tolim.brainid.synchronizer.core.source.DirectorySource;
import cn.tolim.brainid.synchronizer.feishu.client.FeishuDirectoryClient;
import cn.tolim.brainid.synchronizer.feishu.error.FeishuCursorException;
import cn.tolim.brainid.synchronizer.feishu.error.FeishuDirectoryException;
import cn.tolim.brainid.synchronizer.feishu.model.FeishuDepartment;
import cn.tolim.brainid.synchronizer.feishu.model.FeishuUserPage;
import cn.tolim.brainid.synchronizer.feishu.normalizer.FeishuIdentityNormalizer;
import com.lark.oapi.service.contact.v3.model.User;
import com.lark.oapi.service.contact.v3.model.UserStatus;

public final class FeishuDirectorySource implements DirectorySource {

    private static final String PROVIDER = "feishu";

    private final FeishuDirectoryClient client;
    private final String rootDepartmentId;
    private final FeishuIdentityNormalizer normalizer;
    private final FeishuCursorCodec cursorCodec;
    private SyncState state;

    public FeishuDirectorySource(FeishuDirectoryClient client, String rootDepartmentId) {
        this.client = client;
        this.rootDepartmentId = rootDepartmentId;
        this.normalizer = new FeishuIdentityNormalizer();
        this.cursorCodec = new FeishuCursorCodec();
    }

    @Override
    public String provider() {
        return PROVIDER;
    }

    @Override
    public synchronized DirectoryPage fetch(String cursor) {
        if (cursor == null) {
            state = new SyncState(UUID.randomUUID().toString(), departmentIds());
        } else {
            resume(cursor);
        }
        DirectoryPage page = nextPage(state);
        if (page.nextCursor() == null) {
            state = null;
        }
        return page;
    }

    // The root department plus every department below it; a repeated department is a data defect.
    private List<String> departmentIds() {
        Set<String> departmentIds = new LinkedHashSet<>();
        departmentIds.add(rootDepartmentId);
        for (FeishuDepartment department : client.listDescendantDepartments(rootDepartmentId)) {
            if (!departmentIds.add(department.openDepartmentId())) {
                throw new FeishuDirectoryException(
                        "feishu department tree repeats department " + department.openDepartmentId());
            }
        }
        return List.copyOf(departmentIds);
    }

    private void resume(String cursor) {
        FeishuSyncCursor decoded = cursorCodec.decode(cursor);
        if (state == null) {
            throw new FeishuCursorException(
                    "feishu directory cursor does not match an active synchronization run");
        }
        if (!state.runId.equals(decoded.runId())) {
            throw new FeishuCursorException(
                    "feishu directory cursor belongs to a different synchronization run");
        }
        if (state.departmentIndex != decoded.departmentIndex()
                || !Objects.equals(state.pageToken, decoded.pageToken())) {
            throw new FeishuCursorException(
                    "feishu directory cursor is not the next page of the active synchronization run");
        }
    }

    private DirectoryPage nextPage(SyncState run) {
        String departmentId = run.departmentIds.get(run.departmentIndex);
        if (!run.seenPageTokens.add(run.pageToken)) {
            throw new FeishuDirectoryException(
                    "feishu user list repeated page token for department " + departmentId);
        }
        FeishuUserPage page = client.fetch(departmentId, run.pageToken);
        List<DirectoryUser> users = new ArrayList<>(page.users().size());
        for (User user : page.users()) {
            DirectoryUser directoryUser = map(user, departmentId);
            if (run.seenExternalIds.add(directoryUser.profile().identity().externalId())) {
                users.add(directoryUser);
            }
        }
        String nextCursor = advance(run, page, departmentId);
        return new DirectoryPage(users, nextCursor);
    }

    private String advance(SyncState run, FeishuUserPage page, String departmentId) {
        if (page.nextPageToken() != null) {
            if (page.nextPageToken().equals(run.pageToken)) {
                throw new FeishuDirectoryException(
                        "feishu user list repeated page token for department " + departmentId);
            }
            run.pageToken = page.nextPageToken();
        } else {
            run.departmentIndex++;
            run.pageToken = null;
            run.seenPageTokens.clear();
        }
        if (run.departmentIndex == run.departmentIds.size()) {
            return null;
        }
        return cursorCodec.encode(
                new FeishuSyncCursor(run.runId, run.departmentIndex, run.pageToken));
    }

    private DirectoryUser map(User user, String departmentId) {
        try {
            ExternalIdentityProfile profile = normalizer.normalize(user);
            return new DirectoryUser(profile, isActive(user.getStatus()));
        } catch (IllegalArgumentException e) {
            throw new FeishuDirectoryException("feishu department " + departmentId
                    + " contains a user without a stable identity", e);
        }
    }

    private static boolean isActive(UserStatus status) {
        if (status == null) {
            return true;
        }
        return !Boolean.TRUE.equals(status.getIsResigned())
                && !Boolean.TRUE.equals(status.getIsFrozen())
                && !Boolean.TRUE.equals(status.getIsExited())
                && !Boolean.TRUE.equals(status.getIsUnjoin())
                && !Boolean.FALSE.equals(status.getIsActivated());
    }

    private static final class SyncState {

        private final String runId;
        private final List<String> departmentIds;
        private final Set<String> seenExternalIds = new HashSet<>();
        private final Set<String> seenPageTokens = new HashSet<>();
        private int departmentIndex;
        private String pageToken;

        private SyncState(String runId, List<String> departmentIds) {
            this.runId = runId;
            this.departmentIds = departmentIds;
        }
    }
}