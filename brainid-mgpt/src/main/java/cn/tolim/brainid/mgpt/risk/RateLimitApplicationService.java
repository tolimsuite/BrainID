package cn.tolim.brainid.mgpt.risk;

import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.risk.RateLimitRule;
import cn.tolim.brainid.communal.data.risk.RateLimitRuleService;
import cn.tolim.brainid.communal.data.risk.RateLimitRuleStore;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.mgpt.support.PageWindow;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class RateLimitApplicationService {

    private static final int DEFAULT_STATUS = 1;

    private final RateLimitRuleService rateLimitRuleService;
    private final RateLimitRuleStore rateLimitRuleStore;

    public RateLimitApplicationService(RateLimitRuleService rateLimitRuleService,
                                       RateLimitRuleStore rateLimitRuleStore) {
        this.rateLimitRuleService = rateLimitRuleService;
        this.rateLimitRuleStore = rateLimitRuleStore;
    }

    public PageResult<RiskViews.RateLimit> list(Integer page, Integer size,
                                                UserInfo currentUser) {
        PageWindow window = PageWindow.of(page, size);
        List<RiskViews.RateLimit> rows = rateLimitRuleStore
                .page(currentUser.getInstId(), window.offset(), window.size())
                .stream()
                .map(RateLimitApplicationService::view)
                .toList();
        long records = rateLimitRuleStore.count(currentUser.getInstId());
        int totalPages = window.totalPages(records);
        return new PageResult<>(window.page(), totalPages, totalPages, records, rows);
    }

    public RiskViews.RateLimit create(RiskViews.RateLimitRequest request,
                                      UserInfo currentUser) {
        RateLimitRule created = rateLimitRuleService.create(currentUser.getInstId(),
                request.name(), request.scope(), request.limitCount(), request.windowSeconds(),
                status(request.status()), currentUser.getUsername());
        return view(created);
    }

    public RiskViews.RateLimit update(String id, RiskViews.RateLimitRequest request,
                                      UserInfo currentUser) {
        RateLimitRule updated = rateLimitRuleService.update(id, currentUser.getInstId(),
                request.name(), request.scope(), request.limitCount(), request.windowSeconds(),
                status(request.status()));
        return view(updated);
    }

    public void delete(String id, UserInfo currentUser) {
        rateLimitRuleService.delete(id, currentUser.getInstId());
    }

    private static int status(Integer value) {
        return value == null ? DEFAULT_STATUS : value;
    }

    private static RiskViews.RateLimit view(RateLimitRule rule) {
        return new RiskViews.RateLimit(rule.id(), rule.name(), rule.scope().name(),
                rule.limitCount(), rule.windowSeconds(), rule.status(), rule.createdBy(),
                rule.createdDate());
    }
}