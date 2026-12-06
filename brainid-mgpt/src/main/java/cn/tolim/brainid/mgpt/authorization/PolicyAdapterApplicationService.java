package cn.tolim.brainid.mgpt.authorization;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.data.authorization.PolicyAdapter;
import cn.tolim.brainid.communal.data.authorization.PolicyAdapterRepository;
import cn.tolim.brainid.communal.data.authorization.PolicyAdapterValidator;
import cn.tolim.brainid.communal.data.event.AuditEventPublisher;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class PolicyAdapterApplicationService {

    private static final String AGGREGATE = "policy_adapter";

    private static final int DEFAULT_STATUS = 1;

    private final PolicyAdapterRepository policyAdapterRepository;
    private final AuditEventPublisher auditEventPublisher;

    public PolicyAdapterApplicationService(PolicyAdapterRepository policyAdapterRepository,
                                           AuditEventPublisher auditEventPublisher) {
        this.policyAdapterRepository = policyAdapterRepository;
        this.auditEventPublisher = auditEventPublisher;
    }

    @Transactional(readOnly = true)
    public AuthorizationPage<PolicyAdapterViews.PolicyAdapterView> adapters(int page, int size,
                                                                            UserInfo currentUser) {
        String instId = currentUser.getInstId();
        long total = policyAdapterRepository.count(instId);
        List<PolicyAdapterViews.PolicyAdapterView> rows = policyAdapterRepository
                .list(instId, AuthorizationPage.pageSize(size),
                        AuthorizationPage.offset(page, size))
                .stream()
                .map(PolicyAdapterApplicationService::view)
                .toList();
        return new AuthorizationPage<>(AuthorizationPage.pageNumber(page),
                AuthorizationPage.pageSize(size), total, rows);
    }

    @Transactional(readOnly = true)
    public PolicyAdapterViews.PolicyAdapterView adapter(String id, UserInfo currentUser) {
        return view(requireAdapter(currentUser.getInstId(), id));
    }

    @Transactional
    public PolicyAdapterViews.PolicyAdapterView create(
            PolicyAdapterViews.PolicyAdapterRequest request, UserInfo currentUser) {
        String instId = currentUser.getInstId();
        PolicyAdapterValidator.PolicyAdapterTarget target =
                PolicyAdapterValidator.validate(request.type(), request.tableName());
        int status = request.status() == null ? DEFAULT_STATUS : request.status();
        PolicyAdapter adapter = policyAdapterRepository.insert(instId, request.name().trim(),
                target.type(), target.tableName(), status, currentUser.getId());
        publish("POLICY_ADAPTER_CREATED", adapter, currentUser);
        return view(adapter);
    }

    @Transactional
    public PolicyAdapterViews.PolicyAdapterView update(
            String id, PolicyAdapterViews.PolicyAdapterRequest request, UserInfo currentUser) {
        String instId = currentUser.getInstId();
        PolicyAdapter existing = requireAdapter(instId, id);
        PolicyAdapterValidator.PolicyAdapterTarget target =
                PolicyAdapterValidator.validate(request.type(), request.tableName());
        int status = request.status() == null ? existing.status() : request.status();
        if (!policyAdapterRepository.update(instId, id, request.name().trim(), target.type(),
                target.tableName(), status)) {
            throw new NotFoundException("POLICY_ADAPTER_NOT_FOUND",
                    "Policy adapter was not found: " + id);
        }
        PolicyAdapter adapter = new PolicyAdapter(id, instId, request.name().trim(),
                target.type(), target.tableName(), status, existing.createdBy(),
                existing.createdDate());
        publish("POLICY_ADAPTER_UPDATED", adapter, currentUser);
        return view(adapter);
    }

    @Transactional
    public void delete(String id, UserInfo currentUser) {
        String instId = currentUser.getInstId();
        PolicyAdapter existing = requireAdapter(instId, id);
        if (!policyAdapterRepository.delete(instId, id)) {
            throw new NotFoundException("POLICY_ADAPTER_NOT_FOUND",
                    "Policy adapter was not found: " + id);
        }
        publish("POLICY_ADAPTER_DELETED", existing, currentUser);
    }

    private PolicyAdapter requireAdapter(String instId, String id) {
        PolicyAdapter adapter = policyAdapterRepository.findById(instId, id);
        if (adapter == null) {
            throw new NotFoundException("POLICY_ADAPTER_NOT_FOUND",
                    "Policy adapter was not found: " + id);
        }
        return adapter;
    }

    private void publish(String eventType, PolicyAdapter adapter, UserInfo currentUser) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("name", adapter.name());
        payload.put("type", adapter.type());
        payload.put("tableName", adapter.tableName());
        payload.put("status", adapter.status());
        auditEventPublisher.publish(adapter.instId(), null, currentUser.getId(),
                currentUser.getUsername(), eventType, AGGREGATE, adapter.id(), payload);
    }

    private static PolicyAdapterViews.PolicyAdapterView view(PolicyAdapter adapter) {
        return new PolicyAdapterViews.PolicyAdapterView(adapter.id(), adapter.name(),
                adapter.type(), adapter.tableName(), adapter.status(), adapter.createdBy(),
                adapter.createdDate());
    }
}