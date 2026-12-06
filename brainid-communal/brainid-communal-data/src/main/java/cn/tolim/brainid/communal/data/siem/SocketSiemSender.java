package cn.tolim.brainid.communal.data.siem;

import org.springframework.stereotype.Component;

import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import java.io.IOException;
import java.io.OutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

@Component
public class SocketSiemSender implements SiemSender {

    private static final int TIMEOUT_MILLIS = 5000;

    @Override
    public Result send(SiemTarget target, String message) {
        byte[] payload = message.getBytes(StandardCharsets.UTF_8);
        try {
            if (target.protocol() == SiemProtocol.UDP) {
                sendDatagram(target, payload);
            } else {
                sendStream(target, payload);
            }
            return Result.success();
        } catch (IOException exception) {
            return Result.failure("connection failed");
        }
    }

    private static void sendDatagram(SiemTarget target, byte[] payload) throws IOException {
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.setSoTimeout(TIMEOUT_MILLIS);
            InetAddress address = InetAddress.getByName(target.host());
            socket.send(new DatagramPacket(payload, payload.length, address, target.port()));
        }
    }

    private static void sendStream(SiemTarget target, byte[] payload) throws IOException {
        // RFC 6587 octet counting frames each record so a collector can split messages on one stream.
        byte[] frameLength = (payload.length + " ").getBytes(StandardCharsets.US_ASCII);
        try (Socket socket = openSocket(target)) {
            socket.setSoTimeout(TIMEOUT_MILLIS);
            OutputStream output = socket.getOutputStream();
            output.write(frameLength);
            output.write(payload);
            output.flush();
        }
    }

    private static Socket openSocket(SiemTarget target) throws IOException {
        if (target.tls()) {
            SSLSocket socket = (SSLSocket) SSLSocketFactory.getDefault().createSocket();
            // The read timeout also bounds the handshake so a silent collector cannot stall the dispatcher.
            socket.setSoTimeout(TIMEOUT_MILLIS);
            socket.connect(new InetSocketAddress(target.host(), target.port()), TIMEOUT_MILLIS);
            socket.startHandshake();
            return socket;
        }
        Socket socket = new Socket();
        socket.connect(new InetSocketAddress(target.host(), target.port()), TIMEOUT_MILLIS);
        return socket;
    }
}