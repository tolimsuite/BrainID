package cn.tolim.brainid.mgpt.risk;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.common.entity.WebContext;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.risk.Quota;
import cn.tolim.brainid.communal.data.risk.QuotaStore;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.mgpt.support.PageWindow;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class QuotaApplicationService {

    private static final int DEFAULT_STATUS = 1;

    private final QuotaStore quotaStore;

    public QuotaApplicationService(QuotaStore quotaStore) {
        this.quotaStore = quotaStore;
    }

    public PageResult<RiskViews.Quota> list(Integer page, Integer size, UserInfo currentUser) {
        PageWindow window = PageWindow.of(page, size);
        List<RiskViews.Quota> rows = quotaStore
                .page(currentUser.getInstId(), window.offset(), window.size())
                .stream()
                .map(QuotaApplicationService::view)
                .toList();
        long records = quotaStore.count(currentUser.getInstId());
        int totalPages = window.totalPages(records);
        return new PageResult<>(window.page(), totalPages, totalPages, records, rows);
    }

    public RiskViews.Quota create(RiskViews.QuotaRequest request, UserInfo currentUser) {
        String instId = currentUser.getInstId();
        if (quotaStore.exists(instId, request.quotaKey(), null)) {
            throw new ConflictException("QUOTA_DUPLICATE",
                    "A quota already exists for key " + request.quotaKey());
        }
        Quota quota = new Quota(WebContext.genId(), instId, request.quotaKey(),
                request.maxValue(), status(request.status()), currentUser.getUsername(), null);
        quotaStore.insert(quota);
        return view(find(quota.id(), instId));
    }

    public RiskViews.Quota update(String id, RiskViews.QuotaRequest request,
                                  UserInfo currentUser) {
        String instId = currentUser.getInstId();
        find(id, instId);
        if (quotaStore.exists(instId, request.quotaKey(), id)) {
            throw new ConflictException("QUOTA_DUPLICATE",
                    "A quota already exists for key " + request.quotaKey());
        }
        Quota quota = new Quota(id, instId, request.quotaKey(), request.maxValue(),
                status(request.status()), null, null);
        if (!quotaStore.update(quota)) {
            throw new NotFoundException("QUOTA_NOT_FOUND", "Quota was not found");
        }
        return view(find(id, instId));
    }

    public void delete(String id, UserInfo currentUser) {
        if (!quotaStore.delete(id, currentUser.getInstId())) {
            throw new NotFoundException("QUOTA_NOT_FOUND", "Quota was not found");
        }
    }

    private Quota find(String id, String instId) {
        return quotaStore.find(id, instId)
                .orElseThrow(() -> new NotFoundException("QUOTA_NOT_FOUND",
                        "Quota was not found"));
    }

    private static int status(Integer value) {
        return value == null ? DEFAULT_STATUS : value;
    }

    private static RiskViews.Quota view(Quota quota) {
        return new RiskViews.Quota(quota.id(), quota.quotaKey(), quota.maxValue(),
                quota.status(), quota.createdBy(), quota.createdDate());
    }
}