package cn.tolim.brainid.mgpt.authorization;

import cn.tolim.brainid.communal.core.error.ConflictException;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.authorization.PolicyEngine;
import cn.tolim.brainid.communal.data.authorization.PolicyModel;
import cn.tolim.brainid.communal.data.authorization.PolicyModelRepository;
import cn.tolim.brainid.communal.data.authorization.PolicyModelValidator;
import cn.tolim.brainid.communal.data.event.AuditEventPublisher;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class PolicyModelApplicationService {

    private static final String AGGREGATE = "policy_model";

    private final PolicyModelRepository policyModelRepository;
    private final PolicyEngine policyEngine;
    private final AuditEventPublisher auditEventPublisher;

    public PolicyModelApplicationService(PolicyModelRepository policyModelRepository,
                                         PolicyEngine policyEngine,
                                         AuditEventPublisher auditEventPublisher) {
        this.policyModelRepository = policyModelRepository;
        this.policyEngine = policyEngine;
        this.auditEventPublisher = auditEventPublisher;
    }

    @Transactional(readOnly = true)
    public AuthorizationPage<PolicyModelViews.PolicyModelView> models(int page, int size,
                                                                      UserInfo currentUser) {
        String instId = currentUser.getInstId();
        long total = policyModelRepository.count(instId);
        List<PolicyModelViews.PolicyModelView> rows = policyModelRepository
                .list(instId, AuthorizationPage.pageSize(size),
                        AuthorizationPage.offset(page, size))
                .stream()
                .map(PolicyModelApplicationService::view)
                .toList();
        return new AuthorizationPage<>(AuthorizationPage.pageNumber(page),
                AuthorizationPage.pageSize(size), total, rows);
    }

    @Transactional(readOnly = true)
    public PolicyModelViews.PolicyModelView model(String id, UserInfo currentUser) {
        return view(requireModel(currentUser.getInstId(), id));
    }

    @Transactional
    public PolicyModelViews.PolicyModelView create(PolicyModelViews.PolicyModelRequest request,
                                                   UserInfo currentUser) {
        String instId = currentUser.getInstId();
        PolicyModelValidator.requireValid(request.modelText());
        String name = request.name().trim();
        boolean isDefault = Boolean.TRUE.equals(request.isDefault());
        requireDefaultAvailable(instId, isDefault, null);
        int status = request.status() == null ? PolicyModel.STATUS_ENABLED : request.status();
        PolicyModel model = policyModelRepository.insert(instId, name, request.modelText(),
                status, isDefault, currentUser.getId());
        policyEngine.invalidate(instId);
        publish("POLICY_MODEL_CREATED", model, currentUser);
        return view(model);
    }

    @Transactional
    public PolicyModelViews.PolicyModelView update(String id,
                                                   PolicyModelViews.PolicyModelRequest request,
                                                   UserInfo currentUser) {
        String instId = currentUser.getInstId();
        PolicyModel existing = requireModel(instId, id);
        PolicyModelValidator.requireValid(request.modelText());
        String name = request.name().trim();
        boolean isDefault = Boolean.TRUE.equals(request.isDefault());
        requireDefaultAvailable(instId, isDefault, id);
        int status = request.status() == null ? existing.status() : request.status();
        if (!policyModelRepository.update(instId, id, name, request.modelText(), status,
                isDefault, currentUser.getId())) {
            throw new NotFoundException("POLICY_MODEL_NOT_FOUND",
                    "Policy model was not found: " + id);
        }
        PolicyModel model = new PolicyModel(id, instId, name, request.modelText(), status,
                isDefault, existing.createdBy(), existing.createdDate(), currentUser.getId(),
                Instant.now());
        policyEngine.invalidate(instId);
        publish("POLICY_MODEL_UPDATED", model, currentUser);
        return view(model);
    }

    @Transactional
    public void delete(String id, UserInfo currentUser) {
        String instId = currentUser.getInstId();
        PolicyModel existing = requireModel(instId, id);
        if (!policyModelRepository.delete(instId, id)) {
            throw new NotFoundException("POLICY_MODEL_NOT_FOUND",
                    "Policy model was not found: " + id);
        }
        policyEngine.invalidate(instId);
        publish("POLICY_MODEL_DELETED", existing, currentUser);
    }

    @Transactional(readOnly = true)
    public PolicyModelViews.PolicyModelValidationView validate(String id, UserInfo currentUser) {
        PolicyModel model = requireModel(currentUser.getInstId(), id);
        try {
            PolicyModelValidator.validate(model.modelText());
            return new PolicyModelViews.PolicyModelValidationView(id, true, null);
        } catch (ValidationException exception) {
            return new PolicyModelViews.PolicyModelValidationView(id, false,
                    exception.getMessage());
        }
    }

    private PolicyModel requireModel(String instId, String id) {
        PolicyModel model = policyModelRepository.findById(instId, id);
        if (model == null) {
            throw new NotFoundException("POLICY_MODEL_NOT_FOUND",
                    "Policy model was not found: " + id);
        }
        return model;
    }

    private void requireDefaultAvailable(String instId, boolean isDefault, String currentId) {
        if (!isDefault) {
            return;
        }
        PolicyModel existing = policyModelRepository.findDefault(instId);
        if (existing != null && !existing.id().equals(currentId)) {
            throw new ConflictException("POLICY_MODEL_DEFAULT_CONFLICT",
                    "Another policy model is already the default: " + existing.name());
        }
    }

    private void publish(String eventType, PolicyModel model, UserInfo currentUser) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("name", model.name());
        payload.put("status", model.status());
        payload.put("isDefault", model.isDefault());
        auditEventPublisher.publish(model.instId(), null, currentUser.getId(),
                currentUser.getUsername(), eventType, AGGREGATE, model.id(), payload);
    }

    private static PolicyModelViews.PolicyModelView view(PolicyModel model) {
        return new PolicyModelViews.PolicyModelView(model.id(), model.name(), model.modelText(),
                model.status(), model.isDefault(), model.createdBy(), model.createdDate(),
                model.modifiedBy(), model.modifiedDate());
    }
}