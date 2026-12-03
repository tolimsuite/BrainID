package cn.tolim.brainid.communal.crypto.cert;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.net.MalformedURLException;
import java.net.URI;
import java.net.URL;
import java.net.URLConnection;
import java.nio.file.Files;

public final class NetUtil {
    private static final Logger _logger = LoggerFactory.getLogger(NetUtil.class);

    private static final int CONNECT_TIMEOUT = 10000;

    private static final int READ_TIMEOUT = 20000;

    private NetUtil() {
    }

    public static InputStream openGetStream(URL url)
            throws IOException {
        URLConnection conn = url.openConnection();

        conn.setConnectTimeout(CONNECT_TIMEOUT);
        conn.setReadTimeout(READ_TIMEOUT);

        return conn.getInputStream();
    }

    public static InputStream openPostStream(URL url, byte[] content, String contentType)
            throws IOException {
        URLConnection conn = url.openConnection();
        conn.setDoOutput(true);

        conn.setConnectTimeout(CONNECT_TIMEOUT);
        conn.setReadTimeout(READ_TIMEOUT);

        if (contentType != null) {
            conn.setRequestProperty("Content-Type", contentType);
        }

        conn.setRequestProperty("Content-Length", String.valueOf(content.length));

        OutputStream out = conn.getOutputStream();
        try {
            out.write(content);
        } finally {
            out.close();
        }

        return conn.getInputStream();
    }

    public static URL download(URL url)
            throws IOException {
        if ("file".equals(url.getProtocol())) {
            return url;
        }

        InputStream in = openGetStream(url);
        File tempFile = null;
        OutputStream out = null;

        try {
            tempFile = Files.createTempFile("portecle", null).toFile();
            out = new BufferedOutputStream(new FileOutputStream(tempFile));
            byte[] buf = new byte[2048];
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
            out.flush();
            out.close();
        } catch (IOException e) {
            try {
                if (out != null) {
                    out.close();
                }
            } finally {
                if (tempFile != null && !tempFile.delete()) {
                    _logger.info("Could not delete temporary file " + tempFile);
                }
            }
            throw e;
        } finally {
            in.close();
        }

        tempFile.deleteOnExit();

        return tempFile.toURI().toURL();
    }

    public static URL toURL(Object obj)
            throws MalformedURLException {
        if (obj instanceof File) {
            return ((File) obj).toURI().toURL();
        } else if (obj instanceof URI) {
            return ((URI) obj).toURL();
        } else {
            return (URL) obj;
        }
    }
}
