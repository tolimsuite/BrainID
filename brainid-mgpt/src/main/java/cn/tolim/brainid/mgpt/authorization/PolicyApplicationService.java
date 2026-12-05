package cn.tolim.brainid.mgpt.authorization;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.apps.entity.Apps;
import cn.tolim.brainid.communal.data.apps.service.AppsService;
import cn.tolim.brainid.communal.data.authorization.ConsoleRole;
import cn.tolim.brainid.communal.data.authorization.ConsoleRoleResolver;
import cn.tolim.brainid.communal.data.authorization.PolicyDefinition;
import cn.tolim.brainid.communal.data.authorization.PolicyEngine;
import cn.tolim.brainid.communal.data.authorization.PolicyRule;
import cn.tolim.brainid.communal.data.eventsourcing.Actor;
import cn.tolim.brainid.communal.data.eventsourcing.ActorResolver;
import cn.tolim.brainid.communal.data.eventsourcing.policy.PolicyCommandService;
import cn.tolim.brainid.communal.data.eventsourcing.policy.PolicyState;
import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.idm.service.UserInfoService;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class PolicyApplicationService {

    private final PolicyEngine policyEngine;
    private final ConsoleRoleResolver consoleRoleResolver;
    private final UserInfoService userInfoService;
    private final AppsService appsService;
    private final OrganizationsService organizationsService;
    private final PolicyCommandService policyCommandService;
    private final ActorResolver actorResolver;

    public PolicyApplicationService(PolicyEngine policyEngine,
                                    ConsoleRoleResolver consoleRoleResolver,
                                    UserInfoService userInfoService,
                                    AppsService appsService,
                                    OrganizationsService organizationsService,
                                    PolicyCommandService policyCommandService,
                                    ActorResolver actorResolver) {
        this.policyEngine = policyEngine;
        this.consoleRoleResolver = consoleRoleResolver;
        this.userInfoService = userInfoService;
        this.appsService = appsService;
        this.organizationsService = organizationsService;
        this.policyCommandService = policyCommandService;
        this.actorResolver = actorResolver;
    }

    @Transactional(readOnly = true)
    public AuthorizationPage<PolicyViews.PolicyView> policies(String ptype, int page, int size,
                                                             UserInfo currentUser) {
        List<PolicyRule> rules = new ArrayList<>();
        if (ptype == null || ptype.isBlank()) {
            rules.addAll(policyEngine.rules(currentUser.getInstId(), PolicyRule.TYPE_PERMISSION));
            rules.addAll(policyEngine.rules(currentUser.getInstId(), PolicyRule.TYPE_GROUPING));
        } else {
            rules.addAll(policyEngine.rules(currentUser.getInstId(), ptype));
        }
        return AuthorizationPage.of(rules.stream().map(PolicyApplicationService::view).toList(),
                page, size);
    }

    @Transactional
    public PolicyViews.PolicyView create(PolicyViews.PolicyCreateRequest request,
                                         UserInfo currentUser) {
        PolicyDefinition definition = new PolicyDefinition(
                request.ptype(),
                request.v0(),
                request.v1(),
                request.v2(),
                request.v3() == null ? "" : request.v3(),
                blankToNull(request.v4()),
                blankToNull(request.v5()),
                blankToNull(request.conditionExpr()));
        PolicyState rule = policyCommandService.add(currentUser.getInstId(), definition,
                currentUser.getId(), actorResolver.resolve());
        // The create response keeps the previous now-stamp; the stored timestamp is database generated.
        return new PolicyViews.PolicyView(rule.id(), rule.ptype(), rule.v0(), rule.v1(), rule.v2(),
                rule.v3(), rule.v4(), rule.v5(), rule.conditionExpr(), rule.createdBy(),
                Instant.now());
    }

    @Transactional
    public void delete(String id, UserInfo currentUser) {
        policyCommandService.delete(currentUser.getInstId(), id, actorResolver.resolve());
    }

    @Transactional(readOnly = true)
    public PolicyViews.EnforceResult enforce(PolicyViews.EnforceRequest request,
                                             UserInfo currentUser) {
        boolean allowed = policyEngine.enforce(currentUser.getInstId(), request.sub(),
                request.dom(), request.obj(), request.act(), request.context());
        return new PolicyViews.EnforceResult(allowed);
    }

    @Transactional(readOnly = true)
    public PolicyViews.SubjectRolesView roles(String subject, UserInfo currentUser) {
        List<String> roles = List.copyOf(
                policyEngine.roles(currentUser.getInstId(), subject));
        return new PolicyViews.SubjectRolesView(subject, roles);
    }

    @Transactional(readOnly = true)
    public PolicyViews.SubjectObjectsView objects(String subject, String domain,
                                                  UserInfo currentUser) {
        List<String> objects = List.copyOf(
                policyEngine.objects(currentUser.getInstId(), subject, domain));
        return new PolicyViews.SubjectObjectsView(subject, domain, objects);
    }

    @Transactional(readOnly = true)
    public PolicyViews.SubjectActionsView actions(String subject, String domain, String object,
                                                  UserInfo currentUser) {
        List<String> actions = List.copyOf(
                policyEngine.actions(currentUser.getInstId(), subject, domain, object));
        return new PolicyViews.SubjectActionsView(subject, domain, object, actions);
    }

    @Transactional(readOnly = true)
    public AuthorizationPage<PolicyViews.ConsoleMemberView> consoleMembers(int page, int size,
                                                                           UserInfo currentUser) {
        String instId = currentUser.getInstId();
        List<ConsoleRoleResolver.ConsoleMembership> memberships = new ArrayList<>();
        for (PolicyRule rule : policyEngine.rules(instId, PolicyRule.TYPE_GROUPING)) {
            if (ConsoleRole.isConsoleRole(rule.v1())) {
                memberships.add(new ConsoleRoleResolver.ConsoleMembership(
                        rule.v0(), ConsoleRole.fromRoleName(rule.v1()), rule.v2(), rule.id()));
            }
        }
        Map<String, UserInfo> users = loadUsers(memberships);
        List<PolicyViews.ConsoleMemberView> views = memberships.stream()
                .map(membership -> consoleMemberView(membership, users.get(membership.userId())))
                .toList();
        return AuthorizationPage.of(views, page, size);
    }

    @Transactional
    public PolicyViews.ConsoleMemberView addConsoleMember(
            PolicyViews.ConsoleMemberCreateRequest request, UserInfo currentUser) {
        String instId = currentUser.getInstId();
        UserInfo user = requireUser(instId, request.userId());
        requireScope(instId, request.role(), request.scopeId());
        PolicyState rule = policyCommandService.add(instId,
                PolicyDefinition.grouping(user.getId(), request.role().roleName(),
                        request.scopeId()),
                currentUser.getId(), actorResolver.resolve());
        return new PolicyViews.ConsoleMemberView(rule.id(), user.getId(), user.getUsername(),
                user.getDisplayName(), request.role(), request.scopeId());
    }

    @Transactional
    public void removeConsoleMember(String userId, ConsoleRole role, String scopeId,
                                    UserInfo currentUser) {
        String instId = currentUser.getInstId();
        requireUser(instId, userId);
        List<ConsoleRoleResolver.ConsoleMembership> matches = consoleRoleResolver
                .memberships(instId, userId).stream()
                .filter(membership -> membership.role() == role
                        && scopeId.equals(membership.scopeId()))
                .toList();
        if (matches.isEmpty()) {
            throw new NotFoundException("CONSOLE_MEMBER_NOT_FOUND",
                    "Console membership was not found for user " + userId
                            + " and role " + role.name());
        }
        Actor actor = actorResolver.resolve();
        for (ConsoleRoleResolver.ConsoleMembership membership : matches) {
            policyCommandService.delete(instId, membership.id(), actor);
        }
    }

    private void requireScope(String instId, ConsoleRole role, String scopeId) {
        switch (role) {
            case INSTANCE_ADMIN -> {
                if (!instId.equals(scopeId)) {
                    throw new ValidationException("CONSOLE_SCOPE_INVALID",
                            "The instance administrator scope must be the current institution");
                }
            }
            case ORG_ADMIN -> {
                Organizations organization = organizationsService.get(scopeId, instId);
                if (organization == null) {
                    throw new NotFoundException("ORGANIZATION_NOT_FOUND",
                            "Organization was not found: " + scopeId);
                }
            }
            case PROJECT_ADMIN -> {
                Apps application = appsService.get(scopeId);
                if (application == null || !instId.equals(application.getInstId())) {
                    throw new NotFoundException("APPLICATION_NOT_FOUND",
                            "Application was not found: " + scopeId);
                }
            }
        }
    }

    private UserInfo requireUser(String instId, String userId) {
        UserInfo user = userInfoService.get(userId, instId);
        if (user == null) {
            throw new NotFoundException("USER_NOT_FOUND", "User was not found: " + userId);
        }
        return user;
    }

    private Map<String, UserInfo> loadUsers(
            List<ConsoleRoleResolver.ConsoleMembership> memberships) {
        List<String> userIds = memberships.stream()
                .map(ConsoleRoleResolver.ConsoleMembership::userId)
                .distinct()
                .toList();
        Map<String, UserInfo> users = new LinkedHashMap<>();
        if (userIds.isEmpty()) {
            return users;
        }
        for (UserInfo user : userInfoService.findByIds(userIds)) {
            users.put(user.getId(), user);
        }
        return users;
    }

    private PolicyViews.ConsoleMemberView consoleMemberView(
            ConsoleRoleResolver.ConsoleMembership membership, UserInfo user) {
        return new PolicyViews.ConsoleMemberView(
                membership.id(),
                membership.userId(),
                user == null ? null : user.getUsername(),
                user == null ? null : user.getDisplayName(),
                membership.role(),
                membership.scopeId());
    }

    private static PolicyViews.PolicyView view(PolicyRule rule) {
        return new PolicyViews.PolicyView(rule.id(), rule.ptype(), rule.v0(), rule.v1(),
                rule.v2(), rule.v3(), rule.v4(), rule.v5(), rule.conditionExpr(),
                rule.createdBy(), rule.createdDate());
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}