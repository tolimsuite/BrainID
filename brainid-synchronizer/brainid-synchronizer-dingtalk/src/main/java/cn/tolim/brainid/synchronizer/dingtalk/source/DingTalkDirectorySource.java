package cn.tolim.brainid.synchronizer.dingtalk.source;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import cn.tolim.brainid.core.identity.external.ExternalIdentityProfile;
import cn.tolim.brainid.synchronizer.dingtalk.model.DingTalkTopUser;
import cn.tolim.brainid.synchronizer.dingtalk.normalizer.DingTalkTopUserNormalizer;
import cn.tolim.brainid.synchronizer.core.model.DirectoryPage;
import cn.tolim.brainid.synchronizer.core.model.DirectoryUser;
import cn.tolim.brainid.synchronizer.core.source.DirectorySource;
import cn.tolim.brainid.synchronizer.dingtalk.client.DingTalkDirectoryClient;
import cn.tolim.brainid.synchronizer.dingtalk.error.DingTalkCursorException;
import cn.tolim.brainid.synchronizer.dingtalk.error.DingTalkDirectoryException;
import cn.tolim.brainid.synchronizer.dingtalk.model.DingTalkDepartment;
import cn.tolim.brainid.synchronizer.dingtalk.model.DingTalkUserPage;
import cn.tolim.brainid.synchronizer.dingtalk.model.DingTalkUserQuery;

public final class DingTalkDirectorySource implements DirectorySource {

    private static final String PROVIDER = "dingtalk";
    private static final String ORDER_FIELD = "custom";

    private final DingTalkDirectoryClient client;
    private final long rootDepartmentId;
    private final int pageSize;
    private final String language;
    private final DingTalkTopUserNormalizer normalizer;
    private final DingTalkCursorCodec cursorCodec;
    private SyncState state;

    public DingTalkDirectorySource(
            DingTalkDirectoryClient client, long rootDepartmentId, int pageSize, String language) {
        this.client = client;
        this.rootDepartmentId = rootDepartmentId;
        this.pageSize = pageSize;
        this.language = language;
        this.normalizer = new DingTalkTopUserNormalizer();
        this.cursorCodec = new DingTalkCursorCodec();
    }

    @Override
    public String provider() {
        return PROVIDER;
    }

    @Override
    public synchronized DirectoryPage fetch(String cursor) {
        if (cursor == null) {
            state = new SyncState(UUID.randomUUID().toString(), loadDepartmentIds(rootDepartmentId));
        } else {
            resume(cursor);
        }
        DirectoryPage page = nextPage(state);
        if (page.nextCursor() == null) {
            state = null;
        }
        return page;
    }

    private void resume(String cursor) {
        DingTalkSyncCursor decoded = cursorCodec.decode(cursor);
        if (state == null) {
            throw new DingTalkCursorException(
                    "dingtalk directory cursor does not match an active synchronization run");
        }
        if (!state.runId.equals(decoded.runId())) {
            throw new DingTalkCursorException(
                    "dingtalk directory cursor belongs to a different synchronization run");
        }
        if (state.departmentIndex != decoded.departmentIndex()
                || state.userCursor != decoded.userCursor()) {
            throw new DingTalkCursorException(
                    "dingtalk directory cursor is not the next page of the active synchronization run");
        }
    }

    private List<Long> loadDepartmentIds(long rootDepartmentId) {
        List<Long> departmentIds = new ArrayList<>();
        Deque<Long> pending = new ArrayDeque<>();
        Set<Long> visited = new HashSet<>();
        pending.addLast(rootDepartmentId);
        while (!pending.isEmpty()) {
            long departmentId = pending.removeFirst();
            if (!visited.add(departmentId)) {
                throw new DingTalkDirectoryException(
                        "dingtalk department tree repeats department " + departmentId);
            }
            departmentIds.add(departmentId);
            for (DingTalkDepartment department : client.listSubDepartments(departmentId)) {
                pending.addLast(department.departmentId());
            }
        }
        return List.copyOf(departmentIds);
    }

    private DirectoryPage nextPage(SyncState run) {
        long departmentId = run.departmentIds.get(run.departmentIndex);
        if (!run.seenUserCursors.add(run.userCursor)) {
            throw new DingTalkDirectoryException("dingtalk user list repeated cursor "
                    + run.userCursor + " for department " + departmentId);
        }
        DingTalkUserPage page = client.listDepartmentUsers(
                new DingTalkUserQuery(departmentId, run.userCursor, pageSize, language, ORDER_FIELD));
        List<DirectoryUser> users = new ArrayList<>(page.users().size());
        for (DingTalkTopUser user : page.users()) {
            DirectoryUser directoryUser = map(user, departmentId);
            if (run.seenExternalIds.add(directoryUser.profile().identity().externalId())) {
                users.add(directoryUser);
            }
        }
        String nextCursor = advance(run, page, departmentId);
        return new DirectoryPage(users, nextCursor);
    }

    private String advance(SyncState run, DingTalkUserPage page, long departmentId) {
        if (page.hasMore()) {
            if (page.nextCursor() == run.userCursor) {
                throw new DingTalkDirectoryException("dingtalk user list repeated cursor "
                        + run.userCursor + " for department " + departmentId);
            }
            run.userCursor = page.nextCursor();
        } else {
            run.departmentIndex++;
            run.userCursor = 0;
            run.seenUserCursors.clear();
        }
        if (run.departmentIndex == run.departmentIds.size()) {
            return null;
        }
        return cursorCodec.encode(
                new DingTalkSyncCursor(run.runId, run.departmentIndex, run.userCursor));
    }

    private DirectoryUser map(DingTalkTopUser user, long departmentId) {
        try {
            ExternalIdentityProfile profile = normalizer.normalize(user);
            return new DirectoryUser(profile, Boolean.TRUE.equals(user.active()));
        } catch (IllegalArgumentException e) {
            throw new DingTalkDirectoryException("dingtalk department " + departmentId
                    + " contains a user without a stable identity", e);
        }
    }

    private static final class SyncState {

        private final String runId;
        private final List<Long> departmentIds;
        private final Set<String> seenExternalIds = new HashSet<>();
        private final Set<Long> seenUserCursors = new HashSet<>();
        private int departmentIndex;
        private long userCursor;

        private SyncState(String runId, List<Long> departmentIds) {
            this.runId = runId;
            this.departmentIds = departmentIds;
        }
    }
}