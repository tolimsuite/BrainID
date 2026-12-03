package cn.tolim.brainid.communal.synchronizer.core.ldap;

import javax.net.ssl.SSLSocketFactory;
import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import java.util.concurrent.Callable;

public final class LdapSslSocketFactory extends SSLSocketFactory {
    private static final ThreadLocal<SSLSocketFactory> CURRENT_FACTORY = new ThreadLocal<>();

    public static SSLSocketFactory getDefault() {
        return currentFactory();
    }

    private static SSLSocketFactory currentFactory() {
        SSLSocketFactory factory = CURRENT_FACTORY.get();
        return factory == null ? (SSLSocketFactory) SSLSocketFactory.getDefault() : factory;
    }

    static <T> T withFactory(SSLSocketFactory factory, Callable<T> action) {
        SSLSocketFactory previousFactory = CURRENT_FACTORY.get();
        CURRENT_FACTORY.set(factory);
        try {
            return action.call();
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException("LDAP operation with configured SSL socket factory failed", e);
        } finally {
            if (previousFactory == null) {
                CURRENT_FACTORY.remove();
            } else {
                CURRENT_FACTORY.set(previousFactory);
            }
        }
    }

    @Override
    public String[] getDefaultCipherSuites() {
        return currentFactory().getDefaultCipherSuites();
    }

    @Override
    public String[] getSupportedCipherSuites() {
        return currentFactory().getSupportedCipherSuites();
    }

    @Override
    public Socket createSocket(Socket socket, String host, int port, boolean autoClose) throws IOException {
        return currentFactory().createSocket(socket, host, port, autoClose);
    }

    @Override
    public Socket createSocket(String host, int port) throws IOException {
        return currentFactory().createSocket(host, port);
    }

    @Override
    public Socket createSocket(String host, int port, InetAddress localHost, int localPort) throws IOException {
        return currentFactory().createSocket(host, port, localHost, localPort);
    }

    @Override
    public Socket createSocket(InetAddress host, int port) throws IOException {
        return currentFactory().createSocket(host, port);
    }

    @Override
    public Socket createSocket(InetAddress address, int port, InetAddress localAddress, int localPort)
            throws IOException {
        return currentFactory().createSocket(address, port, localAddress, localPort);
    }
}
