package cn.tolim.brainid.communal.core.util.net;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.Enumeration;
import java.util.Properties;

public class MacAddress {
    private static final Logger _logger = LoggerFactory.getLogger(MacAddress.class);
    public static String os;

    static {
        Properties prop = System.getProperties();
        os = prop.getProperty("os.name");
        LoggerFactory.getLogger(MacAddress.class).info("OS : " + os);
    }

    public static String getAllHostMacAddress() {
        String hostIpAddress = "";
        try {
            Enumeration<NetworkInterface> netInterfaces = NetworkInterface.getNetworkInterfaces();
            InetAddress inetAddress = null;
            while (netInterfaces.hasMoreElements()) {
                NetworkInterface ni = (NetworkInterface) netInterfaces.nextElement();
                if (ni.getInetAddresses().hasMoreElements()) {
                    inetAddress = (InetAddress) ni.getInetAddresses().nextElement();
                    if (!inetAddress.isLoopbackAddress()) {
                        hostIpAddress += getMac(inetAddress) + ",";
                        LoggerFactory.getLogger(MacAddress.class).info("host MAC : " + getMac(inetAddress));
                    }
                }
            }
        } catch (SocketException e) {
            _logger.error("Failed to read host MAC addresses", e);
            throw new IllegalStateException("Failed to read host MAC addresses", e);
        }
        return hostIpAddress;
    }


    public static String getMac(InetAddress ia) throws SocketException {
        byte[] mac = NetworkInterface.getByInetAddress(ia).getHardwareAddress();


        StringBuffer sb = new StringBuffer("");
        for (int i = 0; i < mac.length; i++) {
            if (i != 0) {
                if (os.startsWith("win") || os.startsWith("Win")) {
                    sb.append("-");
                } else {
                    sb.append(":");
                }
            }
            int temp = mac[i] & 0xff;
            String str = Integer.toHexString(temp);
            if (str.length() == 1) {
                sb.append("0" + str);
            } else {
                sb.append(str);
            }
        }
        return sb.toString().toUpperCase();
    }
}
