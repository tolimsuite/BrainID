package cn.tolim.brainid.communal.data.idm.privacy;

import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.passkey.entity.UserPasskey;
import cn.tolim.brainid.communal.data.passkey.service.UserPasskeyService;
import cn.tolim.brainid.communal.data.social.entity.SocialsAssociate;
import cn.tolim.brainid.communal.data.social.service.SocialsAssociatesService;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.List;

@Service
public class PrivacyExportService {

    private static final int SESSION_LIMIT = 50;
    private static final int EVENT_TYPE_LIMIT = 20;
    private static final int REQUEST_LIMIT = 50;

    private final SocialsAssociatesService socialsAssociatesService;
    private final UserPasskeyService userPasskeyService;
    private final PrivacyDataStore privacyDataStore;
    private final GdprRequestStore gdprRequestStore;
    private final Clock clock;

    public PrivacyExportService(SocialsAssociatesService socialsAssociatesService,
                                UserPasskeyService userPasskeyService,
                                PrivacyDataStore privacyDataStore,
                                GdprRequestStore gdprRequestStore,
                                Clock clock) {
        this.socialsAssociatesService = socialsAssociatesService;
        this.userPasskeyService = userPasskeyService;
        this.privacyDataStore = privacyDataStore;
        this.gdprRequestStore = gdprRequestStore;
        this.clock = clock;
    }

    public UserPrivacyExport export(UserInfo user) {
        return new UserPrivacyExport(
                clock.instant(),
                profile(user),
                socialBindings(user),
                passkeys(user),
                sessions(user),
                privacyDataStore.auditSummary(user.getInstId(), user.getId(), EVENT_TYPE_LIMIT),
                requests(user));
    }

    private static UserPrivacyExport.Profile profile(UserInfo user) {
        return new UserPrivacyExport.Profile(
                user.getId(),
                user.getUsername(),
                user.getDisplayName(),
                user.getNickName(),
                user.getGivenName(),
                user.getFamilyName(),
                user.getEmail(),
                user.getMobile(),
                user.getUserType(),
                user.getEmployeeNumber(),
                user.getDepartmentId(),
                user.getDepartment(),
                user.getJobTitle(),
                user.getOrgId(),
                user.getLocale(),
                user.getTimeZone(),
                user.getPreferredLanguage(),
                user.getStatus(),
                instant(user.getCreatedDate()),
                instant(user.getLastLoginTime()));
    }

    private List<UserPrivacyExport.SocialBinding> socialBindings(UserInfo user) {
        return socialsAssociatesService.queryByUser(user).stream()
                .map(PrivacyExportService::socialBinding)
                .toList();
    }

    private static UserPrivacyExport.SocialBinding socialBinding(SocialsAssociate associate) {
        return new UserPrivacyExport.SocialBinding(
                associate.getProvider(),
                associate.getProviderName(),
                instant(associate.getCreatedDate()));
    }

    private List<UserPrivacyExport.PasskeyMetadata> passkeys(UserInfo user) {
        return userPasskeyService.findByUserId(user.getId()).stream()
                .filter(passkey -> user.getInstId().equals(passkey.getInstId()))
                .map(PrivacyExportService::passkey)
                .toList();
    }

    private static UserPrivacyExport.PasskeyMetadata passkey(UserPasskey passkey) {
        return new UserPrivacyExport.PasskeyMetadata(
                passkey.getDisplayName(),
                passkey.getDeviceType(),
                instant(passkey.getCreatedDate()),
                instant(passkey.getLastUsedDate()),
                passkey.getStatus() == null ? 0 : passkey.getStatus());
    }

    private List<UserPrivacyExport.SessionSummary> sessions(UserInfo user) {
        return privacyDataStore.recentSessions(user.getInstId(), user.getId(), SESSION_LIMIT)
                .stream()
                .map(session -> new UserPrivacyExport.SessionSummary(
                        session.loginTime(),
                        session.logoutTime(),
                        session.sourceIp(),
                        session.browser(),
                        session.platform(),
                        session.provider(),
                        session.sessionStatus()))
                .toList();
    }

    private List<UserPrivacyExport.RequestSummary> requests(UserInfo user) {
        return gdprRequestStore
                .pageByUser(user.getInstId(), user.getId(), 0, REQUEST_LIMIT)
                .stream()
                .map(request -> new UserPrivacyExport.RequestSummary(
                        request.type().name(),
                        request.status().name(),
                        request.requestedDate(),
                        request.completedDate()))
                .toList();
    }

    private static Instant instant(Date date) {
        return date == null ? null : date.toInstant();
    }
}