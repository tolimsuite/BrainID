package cn.tolim.brainid.mgpt.tag;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.event.AuditEventPublisher;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.idm.usertag.UserTag;
import cn.tolim.brainid.communal.data.idm.usertag.UserTagAssignment;
import cn.tolim.brainid.communal.data.idm.usertag.UserTagStore;
import cn.tolim.brainid.mgpt.authorization.ConsoleScopeGuard;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.mgpt.support.PageWindow;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class UserTagApplicationService {

    private static final int DEFAULT_STATUS = 1;

    private static final String AGGREGATE = "user_tag";

    private final UserTagStore userTagStore;
    private final UserInfoService userInfoService;
    private final ConsoleScopeGuard scopeGuard;
    private final AuditEventPublisher auditEventPublisher;
    private final Clock clock;

    public UserTagApplicationService(UserTagStore userTagStore,
                                     UserInfoService userInfoService,
                                     ConsoleScopeGuard scopeGuard,
                                     AuditEventPublisher auditEventPublisher,
                                     Clock clock) {
        this.userTagStore = userTagStore;
        this.userInfoService = userInfoService;
        this.scopeGuard = scopeGuard;
        this.auditEventPublisher = auditEventPublisher;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResult<UserTagViews.UserTagView> fetch(Integer page, Integer size, String name,
                                                      UserInfo currentUser) {
        PageWindow window = PageWindow.of(page, size);
        List<UserTagViews.UserTagView> rows = userTagStore
                .page(currentUser.getInstId(), name, window.offset(), window.size())
                .stream()
                .map(UserTagApplicationService::view)
                .toList();
        long records = userTagStore.count(currentUser.getInstId(), name);
        int totalPages = window.totalPages(records);
        return new PageResult<>(window.page(), totalPages, totalPages, records, rows);
    }

    @Transactional
    public UserTagViews.UserTagView create(UserTagViews.UserTagRequest request,
                                           UserInfo currentUser) {
        String name = request.name().trim();
        requireNameAvailable(name, null, currentUser);
        UserTag tag = new UserTag(
                WebContext.genId(),
                currentUser.getInstId(),
                name,
                request.color(),
                request.status() == null ? DEFAULT_STATUS : request.status(),
                currentUser.getUsername(),
                clock.instant());
        userTagStore.insert(tag);
        publish("USER_TAG_CREATED", tag, currentUser, Map.of());
        return view(tag);
    }

    @Transactional
    public UserTagViews.UserTagView update(String id, UserTagViews.UserTagRequest request,
                                           UserInfo currentUser) {
        UserTag existing = requireTag(id, currentUser);
        String name = request.name().trim();
        requireNameAvailable(name, existing.id(), currentUser);
        UserTag updated = new UserTag(existing.id(), existing.instId(), name,
                request.color(), request.status() == null ? existing.status() : request.status(),
                existing.createdBy(), existing.createdDate());
        if (!userTagStore.update(updated)) {
            throw new NotFoundException("USER_TAG_NOT_FOUND",
                    "User tag was not found: " + id);
        }
        publish("USER_TAG_UPDATED", updated, currentUser, Map.of());
        return view(updated);
    }

    @Transactional
    public void delete(String id, UserInfo currentUser) {
        UserTag existing = requireTag(id, currentUser);
        if (!userTagStore.delete(existing.id(), existing.instId())) {
            throw new NotFoundException("USER_TAG_NOT_FOUND",
                    "User tag was not found: " + id);
        }
        publish("USER_TAG_DELETED", existing, currentUser, Map.of());
    }

    @Transactional(readOnly = true)
    public PageResult<UserTagViews.UserTagView> tagsOfUser(String userId, Integer page,
                                                           Integer size, UserInfo currentUser) {
        requireUser(userId, currentUser);
        PageWindow window = PageWindow.of(page, size);
        List<UserTag> tags = userTagStore.tagsOfUser(currentUser.getInstId(), userId);
        int start = Math.min(window.offset(), tags.size());
        int end = Math.min(start + window.size(), tags.size());
        List<UserTagViews.UserTagView> rows = tags.subList(start, end).stream()
                .map(UserTagApplicationService::view)
                .toList();
        int totalPages = window.totalPages(tags.size());
        return new PageResult<>(window.page(), totalPages, totalPages, tags.size(), rows);
    }

    @Transactional
    public UserTagViews.UserTagView assign(String userId, String tagId, UserInfo currentUser) {
        requireUser(userId, currentUser);
        UserTag tag = requireTag(tagId, currentUser);
        if (userTagStore.existsAssignment(currentUser.getInstId(), userId, tag.id())) {
            throw new ConflictException("USER_TAG_ASSIGNMENT_EXISTS",
                    "The user already carries the tag: " + tagId);
        }
        userTagStore.assign(new UserTagAssignment(WebContext.genId(), currentUser.getInstId(),
                userId, tag.id(), currentUser.getUsername(), clock.instant()));
        publish("USER_TAG_ASSIGNED", tag, currentUser, Map.of("userId", userId));
        return view(tag);
    }

    @Transactional
    public void unassign(String userId, String tagId, UserInfo currentUser) {
        requireUser(userId, currentUser);
        UserTag tag = requireTag(tagId, currentUser);
        if (!userTagStore.unassign(currentUser.getInstId(), userId, tag.id())) {
            throw new NotFoundException("USER_TAG_ASSIGNMENT_NOT_FOUND",
                    "The user does not carry the tag: " + tagId);
        }
        publish("USER_TAG_UNASSIGNED", tag, currentUser, Map.of("userId", userId));
    }

    private void requireNameAvailable(String name, String currentTagId, UserInfo currentUser) {
        UserTag sameName = userTagStore.findByName(currentUser.getInstId(), name);
        if (sameName != null && !sameName.id().equals(currentTagId)) {
            throw new ConflictException("USER_TAG_NAME_EXISTS",
                    "A user tag with the name already exists: " + name);
        }
    }

    private UserTag requireTag(String id, UserInfo currentUser) {
        UserTag tag = userTagStore.findById(id, currentUser.getInstId());
        if (tag == null) {
            throw new NotFoundException("USER_TAG_NOT_FOUND",
                    "User tag was not found: " + id);
        }
        return tag;
    }

    private UserInfo requireUser(String userId, UserInfo currentUser) {
        UserInfo user = userInfoService.get(userId, currentUser.getInstId());
        if (user == null) {
            throw new NotFoundException("USER_NOT_FOUND", "User was not found: " + userId);
        }
        scopeGuard.requireUserScope(currentUser, user);
        return user;
    }

    private void publish(String eventType, UserTag tag, UserInfo currentUser,
                         Map<String, Object> extra) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("name", tag.name());
        payload.put("status", tag.status());
        payload.putAll(extra);
        auditEventPublisher.publish(currentUser.getInstId(), null, currentUser.getId(),
                currentUser.getUsername(), eventType, AGGREGATE, tag.id(), payload);
    }

    private static UserTagViews.UserTagView view(UserTag tag) {
        return new UserTagViews.UserTagView(tag.id(), tag.name(), tag.color(), tag.status(),
                tag.createdBy(), tag.createdDate());
    }
}