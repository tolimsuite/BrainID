package cn.tolim.brainid.sso.radius;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.AuthenticationException;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

public final class RadiusServer {

    private static final Logger LOGGER = LoggerFactory.getLogger(RadiusServer.class);
    private static final byte[] REJECT_MESSAGE =
            "Access denied".getBytes(StandardCharsets.UTF_8);

    private final DatagramSocket socket;
    private final byte[] sharedSecret;
    private final RadiusPacketCodec codec = new RadiusPacketCodec();
    private final RadiusPapCipher papCipher;
    private final RadiusMessageAuthenticator messageAuthenticator;
    private final RadiusResponseAuthenticator responseAuthenticator;
    private final RadiusAuthenticator authenticator;
    private final RadiusClientFilter clientFilter;
    private final RadiusStatusService statusService;
    private volatile boolean running;

    public RadiusServer(DatagramSocket socket,
                        byte[] sharedSecret,
                        RadiusPapCipher papCipher,
                        RadiusMessageAuthenticator messageAuthenticator,
                        RadiusResponseAuthenticator responseAuthenticator,
                        RadiusAuthenticator authenticator,
                        RadiusClientFilter clientFilter,
                        RadiusStatusService statusService) {
        this.socket = socket;
        this.sharedSecret = sharedSecret.clone();
        this.papCipher = papCipher;
        this.messageAuthenticator = messageAuthenticator;
        this.responseAuthenticator = responseAuthenticator;
        this.authenticator = authenticator;
        this.clientFilter = clientFilter;
        this.statusService = statusService;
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
        if (!clientFilter.allows(datagram.getAddress().getHostAddress())) {
            statusService.recordRejected();
            LOGGER.warn("RADIUS request rejected from a non-allowed client: {}",
                    datagram.getAddress().getHostAddress());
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
            case RadiusProtocol.ACCESS_REQUEST -> access(payload, request, datagram);
            case RadiusProtocol.ACCOUNTING_REQUEST ->
                    accounting(payload, request, datagram);
            default -> statusService.recordMalformed();
        }
    }

    private void access(byte[] payload, RadiusPacket request, DatagramPacket datagram) {
        statusService.recordRequest();
        if (!messageAuthenticatorValid(payload, request)) {
            statusService.recordMalformed();
            return;
        }
        List<RadiusAttribute> userNames = request.attributes(RadiusProtocol.ATTRIBUTE_USER_NAME);
        List<RadiusAttribute> passwords =
                request.attributes(RadiusProtocol.ATTRIBUTE_USER_PASSWORD);
        if (userNames.isEmpty() || passwords.isEmpty()) {
            reject(request, datagram);
            return;
        }
        String username = new String(userNames.get(0).value(), StandardCharsets.UTF_8);
        byte[] clearPassword;
        try {
            clearPassword = papCipher.decrypt(sharedSecret, request.authenticator(),
                    passwords.get(0).value());
        } catch (RadiusPacketFormatException exception) {
            reject(request, datagram);
            return;
        }
        try {
            authenticator.authenticate(username, clearPassword);
        } catch (AuthenticationException exception) {
            reject(request, datagram);
            return;
        } finally {
            Arrays.fill(clearPassword, (byte) 0);
        }
        statusService.recordAccepted();
        send(responseAuthenticator.sign(sharedSecret, RadiusProtocol.ACCESS_ACCEPT,
                request.identifier(), request.authenticator(), List.of()), datagram);
    }

    private void accounting(byte[] payload, RadiusPacket request, DatagramPacket datagram) {
        if (!messageAuthenticatorValid(payload, request)) {
            statusService.recordMalformed();
            return;
        }
        send(responseAuthenticator.sign(sharedSecret, RadiusProtocol.ACCOUNTING_RESPONSE,
                request.identifier(), request.authenticator(), List.of()), datagram);
    }

    private boolean messageAuthenticatorValid(byte[] payload, RadiusPacket request) {
        List<RadiusAttribute> attributes =
                request.attributes(RadiusProtocol.ATTRIBUTE_MESSAGE_AUTHENTICATOR);
        if (attributes.isEmpty()) {
            return true;
        }
        byte[] received = attributes.get(0).value();
        return received.length == RadiusProtocol.AUTHENTICATOR_LENGTH
                && messageAuthenticator.verify(sharedSecret, payload, received);
    }

    private void reject(RadiusPacket request, DatagramPacket datagram) {
        statusService.recordRejected();
        send(responseAuthenticator.sign(sharedSecret, RadiusProtocol.ACCESS_REJECT,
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