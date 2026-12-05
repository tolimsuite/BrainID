package cn.tolim.brainid.mgpt.risk;

import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.risk.IpRule;
import cn.tolim.brainid.communal.data.risk.IpRuleService;
import cn.tolim.brainid.communal.data.risk.IpRuleStore;
import cn.tolim.brainid.communal.data.risk.IpRuleType;
import cn.tolim.brainid.mgpt.support.PageResult;
import cn.tolim.brainid.mgpt.support.PageWindow;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;

@Service
public class IpRuleApplicationService {

    private static final int DEFAULT_STATUS = 1;

    private final IpRuleService ipRuleService;
    private final IpRuleStore ipRuleStore;

    public IpRuleApplicationService(IpRuleService ipRuleService, IpRuleStore ipRuleStore) {
        this.ipRuleService = ipRuleService;
        this.ipRuleStore = ipRuleStore;
    }

    public PageResult<RiskViews.IpRule> list(Integer page, Integer size, UserInfo currentUser) {
        PageWindow window = PageWindow.of(page, size);
        List<RiskViews.IpRule> rows = ipRuleStore
                .page(currentUser.getInstId(), window.offset(), window.size())
                .stream()
                .map(IpRuleApplicationService::view)
                .toList();
        long records = ipRuleStore.count(currentUser.getInstId());
        int totalPages = window.totalPages(records);
        return new PageResult<>(window.page(), totalPages, totalPages, records, rows);
    }

    public RiskViews.IpRule create(RiskViews.IpRuleRequest request, UserInfo currentUser) {
        IpRule created = ipRuleService.create(currentUser.getInstId(), request.name(),
                ruleType(request.ruleType()), request.cidr(), status(request.status()),
                request.description(), currentUser.getUsername());
        return view(created);
    }

    public RiskViews.IpRule update(String id, RiskViews.IpRuleRequest request,
                                   UserInfo currentUser) {
        IpRule updated = ipRuleService.update(id, currentUser.getInstId(), request.name(),
                ruleType(request.ruleType()), request.cidr(), status(request.status()),
                request.description());
        return view(updated);
    }

    public void delete(String id, UserInfo currentUser) {
        ipRuleService.delete(id, currentUser.getInstId());
    }

    private static IpRuleType ruleType(String value) {
        if (value != null) {
            try {
                return IpRuleType.valueOf(value.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException exception) {
                throw new ValidationException("IP_RULE_TYPE_INVALID",
                        "IP rule type must be ALLOW or DENY but was " + value, exception);
            }
        }
        throw new ValidationException("IP_RULE_TYPE_INVALID",
                "IP rule type must be ALLOW or DENY");
    }

    private static int status(Integer value) {
        return value == null ? DEFAULT_STATUS : value;
    }

    private static RiskViews.IpRule view(IpRule rule) {
        return new RiskViews.IpRule(rule.id(), rule.name(), rule.ruleType().name(),
                rule.cidr(), rule.status(), rule.description(), rule.createdBy(),
                rule.createdDate());
    }
}