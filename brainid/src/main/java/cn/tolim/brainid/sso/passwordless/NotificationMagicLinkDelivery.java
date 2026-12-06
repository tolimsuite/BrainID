package cn.tolim.brainid.sso.passwordless;

import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.notification.NotificationChannel;
import cn.tolim.brainid.communal.data.notification.NotificationService;
import cn.tolim.brainid.communal.data.notification.NotificationTemplate;
import cn.tolim.brainid.communal.data.notification.NotificationTemplateStore;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class NotificationMagicLinkDelivery implements MagicLinkDelivery {

    static final String TEMPLATE_CODE = "PASSWORDLESS_MAGIC_LINK";

    private static final String DEFAULT_SUBJECT = "Your BrainID sign-in link";
    private static final String DEFAULT_BODY = """
            Hello ${username},

            Use this link to sign in to BrainID:
            ${link}

            The link expires in ${expiresMinutes} minutes. If you did not request it, ignore this email.
            """;

    private final NotificationTemplateStore templateStore;
    private final NotificationService notificationService;

    public NotificationMagicLinkDelivery(NotificationTemplateStore templateStore,
                                         NotificationService notificationService) {
        this.templateStore = templateStore;
        this.notificationService = notificationService;
    }

    @Override
    public void send(UserInfo user, String link, int ttlMinutes) {
        NotificationTemplate template = templateStore
                .page(user.getInstId(), TEMPLATE_CODE, 0, 1).stream()
                .findFirst()
                .orElseGet(() -> defaultTemplate(user.getInstId()));
        notificationService.send(template, user.getEmail(), Map.of(
                "link", link,
                "username", displayName(user),
                "email", user.getEmail(),
                "expiresMinutes", Integer.toString(ttlMinutes)));
    }

    private static NotificationTemplate defaultTemplate(String instId) {
        return new NotificationTemplate(null, instId, TEMPLATE_CODE, NotificationChannel.EMAIL,
                null, DEFAULT_SUBJECT, DEFAULT_BODY, 1, null, null);
    }

    private static String displayName(UserInfo user) {
        return StringUtils.isBlank(user.getDisplayName())
                ? user.getUsername() : user.getDisplayName();
    }
}