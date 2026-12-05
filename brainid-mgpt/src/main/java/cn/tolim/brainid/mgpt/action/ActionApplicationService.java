package cn.tolim.brainid.mgpt.action;

import cn.tolim.brainid.communal.data.action.ActionDefinition;
import cn.tolim.brainid.communal.data.action.ActionDraft;
import cn.tolim.brainid.communal.data.action.ActionService;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ActionApplicationService {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;

    private final ActionService actionService;

    public ActionApplicationService(ActionService actionService) {
        this.actionService = actionService;
    }

    @Transactional(readOnly = true)
    public ActionViews.ActionPage actions(String appId, String hookType, Boolean enabled,
                                          int page, int size, UserInfo currentUser) {
        List<ActionViews.ActionView> rows = actionService
                .actions(currentUser.getInstId(), appId, hookType, enabled).stream()
                .map(ActionApplicationService::view)
                .toList();
        int pageSize = size < 1 ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE);
        int pageNumber = Math.max(page, 1);
        int start = Math.min((pageNumber - 1) * pageSize, rows.size());
        int end = Math.min(start + pageSize, rows.size());
        return new ActionViews.ActionPage(pageNumber, pageSize, rows.size(),
                rows.subList(start, end));
    }

    @Transactional
    public ActionViews.ActionView create(ActionViews.ActionRequest request,
                                         UserInfo currentUser) {
        ActionDefinition created = actionService.create(currentUser.getInstId(),
                draft(request), currentUser.getId());
        return view(created);
    }

    @Transactional
    public ActionViews.ActionView update(String id, ActionViews.ActionRequest request,
                                         UserInfo currentUser) {
        return view(actionService.update(currentUser.getInstId(), id, draft(request)));
    }

    @Transactional
    public void delete(String id, UserInfo currentUser) {
        actionService.delete(currentUser.getInstId(), id);
    }

    private static ActionDraft draft(ActionViews.ActionRequest request) {
        return new ActionDraft(
                request.appId(),
                request.name(),
                request.hookType(),
                request.expression(),
                request.endpoint(),
                request.secret(),
                request.enabled() == null || request.enabled(),
                request.sortIndex() == null ? 0 : request.sortIndex());
    }

    private static ActionViews.ActionView view(ActionDefinition definition) {
        return new ActionViews.ActionView(
                definition.id(),
                definition.appId(),
                definition.name(),
                definition.hookType(),
                definition.expression(),
                definition.endpoint(),
                definition.hasSecret(),
                definition.enabled(),
                definition.sortIndex(),
                definition.createdBy(),
                definition.createdDate());
    }
}