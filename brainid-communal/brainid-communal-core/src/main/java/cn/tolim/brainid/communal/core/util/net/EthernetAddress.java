package cn.tolim.brainid.communal.core.util.net;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Serializable;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.Socket;
import java.security.SecureRandom;
import java.util.Enumeration;
import java.util.Random;

public class EthernetAddress
        implements Serializable, Cloneable, Comparable<EthernetAddress> {
    private static final Logger _logger = LoggerFactory.getLogger(EthernetAddress.class);

    private static final long serialVersionUID = 1L;

    private static final char[] HEX_CHARS = "0123456789abcdefABCDEF".toCharArray();

    protected static Random _rnd;

    protected final long _address;

    private volatile String _asString;


    public EthernetAddress(String addrStr)
            throws NumberFormatException {
        int len = addrStr.length();
        long addr = 0L;

        for (int i = 0, j = 0; j < 6; ++j) {
            if (i >= len) {
                if (j == 5) {
                    addr <<= 8;
                    break;
                }
                throw new NumberFormatException("Incomplete ethernet address (missing one or more digits");
            }

            char c = addrStr.charAt(i);
            ++i;
            int value;

            if (c == ':') {
                value = 0;
            } else {
                if (c >= '0' && c <= '9') {
                    value = (c - '0');
                } else if (c >= 'a' && c <= 'f') {
                    value = (c - 'a' + 10);
                } else if (c >= 'A' && c <= 'F') {
                    value = (c - 'A' + 10);
                } else {
                    throw new NumberFormatException("Non-hex character '" + c + "'");
                }

                if (i < len) {
                    c = addrStr.charAt(i);
                    ++i;
                    if (c != ':') {
                        value = (value << 4);
                        if (c >= '0' && c <= '9') {
                            value |= (c - '0');
                        } else if (c >= 'a' && c <= 'f') {
                            value |= (c - 'a' + 10);
                        } else if (c >= 'A' && c <= 'F') {
                            value |= (c - 'A' + 10);
                        } else {
                            throw new NumberFormatException("Non-hex character '" + c + "'");
                        }
                    }
                }
            }

            addr = (addr << 8) | value;

            if (c != ':') {
                if (i < len) {
                    if (addrStr.charAt(i) != ':') {
                        throw new NumberFormatException("Expected ':', got ('" + addrStr.charAt(i) + "')");
                    }
                    ++i;
                } else if (j < 5) {
                    throw new NumberFormatException("Incomplete ethernet address (missing one or more digits");
                }
            }
        }
        _address = addr;
    }

    public EthernetAddress(byte[] addr)
            throws NumberFormatException {
        if (addr.length != 6) {
            throw new NumberFormatException("Ethernet address has to consist of 6 bytes");
        }
        long l = addr[0] & 0xFF;
        for (int i = 1; i < 6; ++i) {
            l = (l << 8) | (addr[i] & 0xFF);
        }
        _address = l;
    }

    public EthernetAddress(long addr) {
        _address = addr;
    }

    public static EthernetAddress valueOf(byte[] addr)
            throws NumberFormatException {
        return new EthernetAddress(addr);
    }

    public static EthernetAddress valueOf(int[] addr)
            throws NumberFormatException {
        byte[] bAddr = new byte[addr.length];

        for (int i = 0; i < addr.length; ++i) {
            bAddr[i] = (byte) addr[i];
        }
        return new EthernetAddress(bAddr);
    }

    public static EthernetAddress valueOf(String addrStr)
            throws NumberFormatException {
        return new EthernetAddress(addrStr);
    }

    public static EthernetAddress valueOf(long addr) {
        return new EthernetAddress(addr);
    }

    public static EthernetAddress fromInterface() {
        try {
            Enumeration<NetworkInterface> en = NetworkInterface.getNetworkInterfaces();
            while (en.hasMoreElements()) {
                NetworkInterface nint = en.nextElement();
                if (!nint.isLoopback()) {
                    byte[] data = nint.getHardwareAddress();
                    if (data != null && data.length == 6) {
                        return new EthernetAddress(data);
                    }
                }
            }
        } catch (java.net.SocketException e) {
        }
        return null;
    }

    public static EthernetAddress constructMulticastAddress() {
        return constructMulticastAddress(_randomNumberGenerator());
    }

    public static EthernetAddress constructMulticastAddress(Random rnd) {
        byte[] dummy = new byte[6];
        synchronized (rnd) {
            rnd.nextBytes(dummy);
        }
        dummy[0] |= (byte) 0x01;
        return new EthernetAddress(dummy);
    }

    protected synchronized static Random _randomNumberGenerator() {
        if (_rnd == null) {
            _rnd = new SecureRandom();
        }
        return _rnd;
    }

    @Override
    public Object clone() {
        return new EthernetAddress(_address);
    }

    public byte[] asByteArray() {
        byte[] result = new byte[6];
        toByteArray(result);
        return result;
    }

    public byte[] toByteArray() {
        return asByteArray();
    }

    public void toByteArray(byte[] array) {
        if (array.length < 6) {
            throw new IllegalArgumentException("Too small array, need to have space for 6 bytes");
        }
        toByteArray(array, 0);
    }

    public void toByteArray(byte[] array, int pos) {
        if (pos < 0 || (pos + 6) > array.length) {
            throw new IllegalArgumentException("Illegal offset (" + pos + "), need room for 6 bytes");
        }
        int i = (int) (_address >> 32);
        array[pos++] = (byte) (i >> 8);
        array[pos++] = (byte) i;
        i = (int) _address;
        array[pos++] = (byte) (i >> 24);
        array[pos++] = (byte) (i >> 16);
        array[pos++] = (byte) (i >> 8);
        array[pos] = (byte) i;
    }

    public long toLong() {
        return _address;
    }

    public boolean isMulticastAddress() {
        return (((int) (_address >> 40)) & 0x01) != 0;
    }

    public boolean isLocallyAdministeredAddress() {
        return (((int) (_address >> 40)) & 0x02) != 0;
    }

    @Override
    public boolean equals(Object o) {
        if (o == this) {
            return true;
        }
        if (o == null) {
            return false;
        }
        if (o.getClass() != getClass()) {
            return false;
        }
        return ((EthernetAddress) o)._address == _address;
    }

    @Override
    public int compareTo(EthernetAddress other) {
        long l = _address - other._address;
        if (l < 0L) {
            return -1;
        }
        return (l == 0L) ? 0 : 1;
    }

    @Override
    public String toString() {
        String str = _asString;
        if (str != null) {
            return str;
        }

        StringBuilder b = new StringBuilder(17);
        int i1 = (int) (_address >> 32);
        int i2 = (int) _address;

        _appendHex(b, i1 >> 8);
        b.append(':');
        _appendHex(b, i1);
        b.append(':');
        _appendHex(b, i2 >> 24);
        b.append(':');
        _appendHex(b, i2 >> 16);
        b.append(':');
        _appendHex(b, i2 >> 8);
        b.append(':');
        _appendHex(b, i2);
        _asString = str = b.toString();
        return str;
    }

    private final void _appendHex(StringBuilder sb, int hex) {
        sb.append(HEX_CHARS[(hex >> 4) & 0xF]);
        sb.append(HEX_CHARS[(hex & 0x0f)]);
    }

    public boolean isPortAvailable(String host, int port) {
        Socket socket = new Socket();
        try {
            socket.connect(new InetSocketAddress(host, port));
        } catch (IOException e) {
            _logger.debug("IOException", e);
            return false;
        } finally {
            try {
                socket.close();
            } catch (IOException e) {
                _logger.debug("IOException Close ", e);
            }
        }
        return true;
    }
}
