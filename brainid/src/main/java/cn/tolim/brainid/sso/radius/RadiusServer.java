package cn.tolim.brainid.sso.radius;

import cn.tolim.brainid.communal.data.radius.RadiusAccountingRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.AuthenticationException;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

public final class RadiusServer {

    private static final Logger LOGGER = LoggerFactory.getLogger(RadiusServer.class);
    private static final byte[] REJECT_MESSAGE =
            "Access denied".getBytes(StandardCharsets.UTF_8);
    private static final byte[] STATUS_MESSAGE =
            "RADIUS server is alive".getBytes(StandardCharsets.UTF_8);

    private final DatagramSocket socket;
    private final RadiusClientSecrets clientSecrets;
    private final RadiusPacketCodec codec = new RadiusPacketCodec();
    private final RadiusPapCipher papCipher;
    private final RadiusMessageAuthenticator messageAuthenticator;
    private final RadiusResponseAuthenticator responseAuthenticator;
    private final RadiusAuthenticator authenticator;
    private final RadiusStatusService statusService;
    private final RadiusAccountingRepository accountingRepository;
    private final RadiusReplyAttributes replyAttributes;
    private volatile boolean running;

    public RadiusServer(DatagramSocket socket,
                        RadiusClientSecrets clientSecrets,
                        RadiusPapCipher papCipher,
                        RadiusMessageAuthenticator messageAuthenticator,
                        RadiusResponseAuthenticator responseAuthenticator,
                        RadiusAuthenticator authenticator,
                        RadiusStatusService statusService,
                        RadiusAccountingRepository accountingRepository,
                        RadiusReplyAttributes replyAttributes) {
        this.socket = socket;
        this.clientSecrets = clientSecrets;
        this.papCipher = papCipher;
        this.messageAuthenticator = messageAuthenticator;
        this.responseAuthenticator = responseAuthenticator;
        this.authenticator = authenticator;
        this.statusService = statusService;
        this.accountingRepository = accountingRepository;
        this.replyAttributes = replyAttributes;
    }

    public void start() {
        running = true;
        Thread thread = new Thread(this::serve, "brainid-radius");
        thread.setDaemon(true);
        thread.setUncaughtExceptionHandler((failedThread, failure) ->
                LOGGER.error("RADIUS listener stopped", failure));
        thread.start();
    }

    public void stop() {
        running = false;
        socket.close();
    }

    private void serve() {
        byte[] buffer = new byte[RadiusProtocol.MAX_PACKET_LENGTH + 1];
        while (running) {
            DatagramPacket datagram = new DatagramPacket(buffer, buffer.length);
            try {
                socket.receive(datagram);
            } catch (IOException exception) {
                if (running) {
                    throw new IllegalStateException("RADIUS socket receive failed", exception);
                }
                return;
            }
            try {
                handle(datagram);
            } catch (RuntimeException exception) {
                statusService.recordRejected();
                LOGGER.error("RADIUS request processing failed", exception);
            }
        }
    }

    private void handle(DatagramPacket datagram) {
        String clientAddress = datagram.getAddress().getHostAddress();
        Optional<byte[]> secret = clientSecrets.secretFor(clientAddress);
        if (secret.isEmpty()) {
            statusService.recordRejected();
            LOGGER.warn("RADIUS request rejected from a non-allowed client: {}", clientAddress);
            return;
        }
        byte[] payload = Arrays.copyOfRange(datagram.getData(),
                datagram.getOffset(), datagram.getOffset() + datagram.getLength());
        if (payload.length > RadiusProtocol.MAX_PACKET_LENGTH) {
            statusService.recordMalformed();
            return;
        }
        RadiusPacket request;
        try {
            request = codec.parse(payload);
        } catch (RadiusPacketFormatException exception) {
            statusService.recordMalformed();
            return;
        }
        switch (request.code()) {
            case RadiusProtocol.ACCESS_REQUEST -> access(payload, request, datagram, secret.get());
            case RadiusProtocol.ACCOUNTING_REQUEST ->
                    accounting(payload, request, datagram, secret.get());
            case RadiusProtocol.STATUS_SERVER ->
                    statusServer(payload, request, datagram, secret.get());
            default -> statusService.recordMalformed();
        }
    }

    private void access(byte[] payload, RadiusPacket request, DatagramPacket datagram,
                        byte[] secret) {
        statusService.recordRequest();
        if (!messageAuthenticatorValid(payload, request, secret)) {
            statusService.recordMalformed();
            return;
        }
        List<RadiusAttribute> userNames = request.attributes(RadiusProtocol.ATTRIBUTE_USER_NAME);
        List<RadiusAttribute> passwords =
                request.attributes(RadiusProtocol.ATTRIBUTE_USER_PASSWORD);
        List<RadiusAttribute> chapPasswords =
                request.attributes(RadiusProtocol.ATTRIBUTE_CHAP_PASSWORD);
        if (userNames.isEmpty() || (passwords.isEmpty() && chapPasswords.isEmpty())) {
            reject(request, datagram, secret);
            return;
        }
        String username = new String(userNames.get(0).value(), StandardCharsets.UTF_8);
        if (!passwords.isEmpty()) {
            if (!authenticatePap(username, passwords.get(0), request, secret)) {
                reject(request, datagram, secret);
                return;
            }
        } else if (!authenticateChap(username, chapPasswords.get(0), request)) {
            reject(request, datagram, secret);
            return;
        }
        statusService.recordAccepted();
        send(responseAuthenticator.sign(secret, RadiusProtocol.ACCESS_ACCEPT,
                request.identifier(), request.authenticator(),
                replyAttributes.accessAccept()), datagram);
    }

    private boolean authenticatePap(String username, RadiusAttribute password,
                                    RadiusPacket request, byte[] secret) {
        byte[] clearPassword;
        try {
            clearPassword = papCipher.decrypt(secret, request.authenticator(), password.value());
        } catch (RadiusPacketFormatException exception) {
            return false;
        }
        try {
            authenticator.authenticate(username, clearPassword);
            return true;
        } catch (AuthenticationException exception) {
            return false;
        } finally {
            Arrays.fill(clearPassword, (byte) 0);
        }
    }

    private boolean authenticateChap(String username, RadiusAttribute chapPassword,
                                     RadiusPacket request) {
        byte[] challenge = chapChallenge(request);
        try {
            authenticator.authenticateChap(username, chapPassword.value(), challenge);
            return true;
        } catch (AuthenticationException exception) {
            return false;
        }
    }

    private byte[] chapChallenge(RadiusPacket request) {
        List<RadiusAttribute> attributes =
                request.attributes(RadiusProtocol.ATTRIBUTE_CHAP_CHALLENGE);
        if (attributes.isEmpty() || attributes.get(0).value().length == 0) {
            // RFC 2865 section 2.2 uses the Request Authenticator when no CHAP-Challenge is sent.
            return request.authenticator();
        }
        return attributes.get(0).value();
    }

    private void accounting(byte[] payload, RadiusPacket request, DatagramPacket datagram,
                            byte[] secret) {
        if (!messageAuthenticatorValid(payload, request, secret)) {
            statusService.recordMalformed();
            return;
        }
        RadiusAccountingEvents.parse(request, Instant.now(), datagram.getAddress())
                .ifPresent(accountingRepository::save);
        send(responseAuthenticator.sign(secret, RadiusProtocol.ACCOUNTING_RESPONSE,
                request.identifier(), request.authenticator(), List.of()), datagram);
    }

    private void statusServer(byte[] payload, RadiusPacket request, DatagramPacket datagram,
                              byte[] secret) {
        statusService.recordRequest();
        if (request.attributes(RadiusProtocol.ATTRIBUTE_MESSAGE_AUTHENTICATOR).isEmpty()
                || !messageAuthenticatorValid(payload, request, secret)) {
            statusService.recordMalformed();
            return;
        }
        send(responseAuthenticator.sign(secret, RadiusProtocol.ACCESS_ACCEPT,
                request.identifier(), request.authenticator(),
                statusResponse(secret, request)), datagram);
    }

    // RFC 5997 answers a Status-Server probe with Access-Accept plus a Message-Authenticator.
    private List<RadiusAttribute> statusResponse(byte[] secret, RadiusPacket request) {
        List<RadiusAttribute> attributes = new ArrayList<>(2);
        attributes.add(new RadiusAttribute(RadiusProtocol.ATTRIBUTE_REPLY_MESSAGE, STATUS_MESSAGE));
        attributes.add(new RadiusAttribute(
                RadiusProtocol.ATTRIBUTE_MESSAGE_AUTHENTICATOR, new byte[RadiusProtocol.AUTHENTICATOR_LENGTH]));
        byte[] messageAuthenticatorValue = messageAuthenticator.computeForResponse(secret,
                RadiusProtocol.ACCESS_ACCEPT, request.identifier(), request.authenticator(),
                attributes);
        attributes.set(1, new RadiusAttribute(
                RadiusProtocol.ATTRIBUTE_MESSAGE_AUTHENTICATOR, messageAuthenticatorValue));
        return attributes;
    }

    private boolean messageAuthenticatorValid(byte[] payload, RadiusPacket request, byte[] secret) {
        List<RadiusAttribute> attributes =
                request.attributes(RadiusProtocol.ATTRIBUTE_MESSAGE_AUTHENTICATOR);
        if (attributes.isEmpty()) {
            return true;
        }
        byte[] received = attributes.get(0).value();
        return received.length == RadiusProtocol.AUTHENTICATOR_LENGTH
                && messageAuthenticator.verify(secret, payload, received);
    }

    private void reject(RadiusPacket request, DatagramPacket datagram, byte[] secret) {
        statusService.recordRejected();
        send(responseAuthenticator.sign(secret, RadiusProtocol.ACCESS_REJECT,
                        request.identifier(), request.authenticator(),
                        List.of(new RadiusAttribute(
                                RadiusProtocol.ATTRIBUTE_REPLY_MESSAGE, REJECT_MESSAGE))),
                datagram);
    }

    private void send(byte[] response, DatagramPacket request) {
        DatagramPacket packet = new DatagramPacket(
                response, response.length, request.getSocketAddress());
        try {
            socket.send(packet);
        } catch (IOException exception) {
            throw new IllegalStateException("RADIUS response could not be sent", exception);
        }
    }
}