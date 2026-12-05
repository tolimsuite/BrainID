package cn.tolim.brainid.mgpt.lifecycle;

import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.idm.entity.Organizations;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.lifecycle.Invitation;
import cn.tolim.brainid.communal.data.lifecycle.InvitationService;
import cn.tolim.brainid.communal.data.lifecycle.InvitationStatus;
import cn.tolim.brainid.communal.data.lifecycle.IssuedInvitation;
import cn.tolim.brainid.communal.data.organization.service.OrganizationsService;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;

@Service
public class InvitationApplicationService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int DEFAULT_PAGE_SIZE = 20;

    private final InvitationService invitationService;
    private final OrganizationsService organizationsService;

    public InvitationApplicationService(InvitationService invitationService,
                                        OrganizationsService organizationsService) {
        this.invitationService = invitationService;
        this.organizationsService = organizationsService;
    }

    public InvitationViews.InvitationPage fetch(String status, String email,
                                                Integer page, Integer size,
                                                UserInfo currentUser) {
        int currentPage = page == null || page < 1 ? 1 : page;
        int pageSize = size == null ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE);
        if (pageSize < 1) {
            pageSize = DEFAULT_PAGE_SIZE;
        }
        InvitationStatus statusFilter = parseStatus(status);
        String emailFilter = email == null || email.isBlank()
                ? null : email.trim().toLowerCase(Locale.ROOT);
        long total = invitationService.count(
                currentUser.getInstId(), statusFilter, emailFilter);
        List<Invitation> invitations = invitationService.page(
                currentUser.getInstId(), statusFilter, emailFilter,
                (currentPage - 1) * pageSize, pageSize);
        return new InvitationViews.InvitationPage(
                currentPage,
                pageSize,
                total,
                invitations.stream().map(InvitationApplicationService::view).toList());
    }

    public InvitationViews.InvitationCreated create(InvitationViews.InvitationCreate request,
                                                    UserInfo currentUser) {
        Organizations organization =
                organizationsService.get(request.orgId(), currentUser.getInstId());
        if (organization == null) {
            throw new NotFoundException("ORGANIZATION_NOT_FOUND",
                    "Organization was not found: " + request.orgId());
        }
        IssuedInvitation issued = invitationService.create(
                currentUser.getInstId(),
                request.email(),
                request.orgId(),
                request.ttlHours(),
                currentUser.getUsername());
        Invitation invitation = issued.invitation();
        return new InvitationViews.InvitationCreated(
                invitation.id(),
                invitation.email(),
                invitation.orgId(),
                issued.token(),
                invitation.expires(),
                invitation.status().name());
    }

    public void revoke(String id, UserInfo currentUser) {
        invitationService.revoke(id, currentUser.getInstId());
    }

    private static InvitationStatus parseStatus(String status) {
        if (status == null || status.isBlank()) {
            return null;
        }
        try {
            return InvitationStatus.valueOf(status.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new ValidationException("INVITATION_STATUS_INVALID",
                    "Unsupported invitation status: " + status, exception);
        }
    }

    private static InvitationViews.InvitationView view(Invitation invitation) {
        return new InvitationViews.InvitationView(
                invitation.id(),
                invitation.email(),
                invitation.orgId(),
                invitation.status().name(),
                invitation.expires(),
                invitation.invitedBy(),
                invitation.createdDate(),
                invitation.acceptedDate());
    }
}