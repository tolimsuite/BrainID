package cn.tolim.brainid.mgpt.radius;

import cn.tolim.brainid.communal.core.constant.auth.ConstsStatus;
import cn.tolim.brainid.communal.core.error.NotFoundException;
import cn.tolim.brainid.communal.core.error.ValidationException;
import cn.tolim.brainid.communal.data.event.AuditEventPublisher;
import cn.tolim.brainid.communal.data.idm.entity.UserInfo;
import cn.tolim.brainid.communal.data.radius.RadiusClient;
import cn.tolim.brainid.communal.data.radius.RadiusClientRepository;
import cn.tolim.brainid.communal.data.radius.RadiusSecretCipher;
import cn.tolim.brainid.communal.data.risk.CidrMatcher;
import cn.tolim.brainid.mgpt.support.PageWindow;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

@Service
public class RadiusClientApplicationService {

    private static final String AGGREGATE = "radius_client";

    private final RadiusClientRepository repository;
    private final AuditEventPublisher publisher;
    private final String clientSecretKey;
    private final Clock clock;

    public RadiusClientApplicationService(RadiusClientRepository repository,
                                          AuditEventPublisher publisher,
                                          @Value("${brainid.radius.client-secret-key:}")
                                          String clientSecretKey,
                                          Clock clock) {
        this.repository = repository;
        this.publisher = publisher;
        this.clientSecretKey = clientSecretKey;
        this.clock = clock;
    }

    public RadiusClientViews.ClientPage page(Integer page, Integer size, UserInfo currentUser) {
        PageWindow window = PageWindow.of(page, size);
        long total = repository.count(currentUser.getInstId());
        List<RadiusClientViews.ClientView> rows =
                repository.page(currentUser.getInstId(), window.size(), window.offset()).stream()
                        .map(RadiusClientApplicationService::view)
                        .toList();
        return new RadiusClientViews.ClientPage(window.page(), window.size(), total, rows);
    }

    @Transactional
    public RadiusClientViews.ClientView create(RadiusClientViews.ClientRequest request,
                                               UserInfo currentUser) {
        if (StringUtils.isBlank(request.secret())) {
            throw new ValidationException("RADIUS_CLIENT_SECRET_REQUIRED",
                    "A shared secret is required to create a RADIUS client");
        }
        String name = request.name().trim();
        RadiusClient stored = repository.insert(new RadiusClient(
                null,
                currentUser.getInstId(),
                name,
                cidr(request.cidr()),
                encrypt(name, request.secret()),
                status(request.status()),
                clock.instant()));
        publish("RADIUS_CLIENT_CREATED", stored, currentUser);
        return view(stored);
    }

    @Transactional
    public RadiusClientViews.ClientView update(String id, RadiusClientViews.ClientRequest request,
                                               UserInfo currentUser) {
        RadiusClient existing = require(id, currentUser);
        String name = request.name().trim();
        RadiusClient updated = new RadiusClient(
                existing.id(),
                existing.instId(),
                name,
                cidr(request.cidr()),
                secret(request.secret(), existing, name),
                status(request.status()),
                existing.createdDate());
        if (!repository.update(updated)) {
            throw notFound(id);
        }
        publish("RADIUS_CLIENT_UPDATED", updated, currentUser);
        return view(updated);
    }

    @Transactional
    public void delete(String id, UserInfo currentUser) {
        RadiusClient existing = require(id, currentUser);
        if (!repository.delete(currentUser.getInstId(), id)) {
            throw notFound(id);
        }
        publish("RADIUS_CLIENT_DELETED", existing, currentUser);
    }

    private RadiusClient require(String id, UserInfo currentUser) {
        return repository.find(currentUser.getInstId(), id)
                .orElseThrow(() -> notFound(id));
    }

    private byte[] secret(String provided, RadiusClient existing, String name) {
        if (StringUtils.isNotBlank(provided)) {
            return encrypt(name, provided);
        }
        if (name.equals(existing.name())) {
            return existing.secretCiphertext();
        }
        // The ciphertext AAD binds the client name, so a rename must re-encrypt the stored secret.
        byte[] plaintext = RadiusSecretCipher.decrypt(
                keyMaterial(), existing.name(), existing.secretCiphertext());
        try {
            return RadiusSecretCipher.encrypt(keyMaterial(), name, plaintext);
        } finally {
            Arrays.fill(plaintext, (byte) 0);
        }
    }

    private byte[] encrypt(String name, String secret) {
        return RadiusSecretCipher.encrypt(keyMaterial(), name,
                secret.getBytes(StandardCharsets.UTF_8));
    }

    private byte[] keyMaterial() {
        if (StringUtils.isBlank(clientSecretKey)) {
            throw new IllegalStateException(
                    "brainid.radius.client-secret-key is required to store RADIUS client secrets");
        }
        return clientSecretKey.getBytes(StandardCharsets.UTF_8);
    }

    private static String cidr(String value) {
        String cidr = value.trim();
        if (!CidrMatcher.isValid(cidr)) {
            throw new ValidationException("RADIUS_CLIENT_CIDR_INVALID",
                    "RADIUS client cidr must be an IPv4 or IPv6 address or subnet: " + cidr);
        }
        return cidr;
    }

    private static int status(Integer value) {
        return value == null ? ConstsStatus.ACTIVE : value;
    }

    private static NotFoundException notFound(String id) {
        return new NotFoundException("RADIUS_CLIENT_NOT_FOUND",
                "RADIUS client was not found: " + id);
    }

    private void publish(String eventType, RadiusClient client, UserInfo currentUser) {
        publisher.publish(client.instId(), null, currentUser.getId(), currentUser.getUsername(),
                eventType, AGGREGATE, client.id(),
                Map.of("name", client.name(), "cidr", client.cidr(), "status", client.status()));
    }

    private static RadiusClientViews.ClientView view(RadiusClient client) {
        return new RadiusClientViews.ClientView(client.id(), client.instId(), client.name(),
                client.cidr(), client.status(), client.createdDate());
    }
}