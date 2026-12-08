package cn.tolim.brainid.mgt.monitor.web;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;

import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.WriteListener;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;

final class BoundedResponseWrapper extends HttpServletResponseWrapper {

    private static final int MAX_CAPTURE_BYTES = 8 * 1024;
    private static final int MAX_CAPTURE_CHARS = 8 * 1024;

    private final ByteArrayOutputStream capturedBytes = new ByteArrayOutputStream();
    private final StringBuilder capturedCharacters = new StringBuilder();
    private ServletOutputStream outputStream;
    private PrintWriter writer;
    private boolean writerUsed;

    BoundedResponseWrapper(HttpServletResponse response) {
        super(response);
    }

    @Override
    public ServletOutputStream getOutputStream() throws IOException {
        if (writerUsed) {
            throw new IllegalStateException("getWriter() has already been called for this response");
        }
        if (outputStream == null) {
            ServletOutputStream delegate = super.getOutputStream();
            outputStream = new ServletOutputStream() {
                @Override
                public boolean isReady() {
                    return delegate.isReady();
                }

                @Override
                public void setWriteListener(WriteListener listener) {
                    delegate.setWriteListener(listener);
                }

                @Override
                public void write(int value) throws IOException {
                    delegate.write(value);
                    capture(value);
                }

                @Override
                public void write(byte[] buffer, int offset, int length) throws IOException {
                    delegate.write(buffer, offset, length);
                    capture(buffer, offset, length);
                }

                @Override
                public void flush() throws IOException {
                    delegate.flush();
                }

                @Override
                public void close() throws IOException {
                    delegate.close();
                }
            };
        }
        return outputStream;
    }

    @Override
    public PrintWriter getWriter() throws IOException {
        if (outputStream != null) {
            throw new IllegalStateException("getOutputStream() has already been called for this response");
        }
        if (writer == null) {
            writerUsed = true;
            PrintWriter delegate = super.getWriter();
            writer = new PrintWriter(new Writer() {
                @Override
                public void write(char[] buffer, int offset, int length) throws IOException {
                    delegate.write(buffer, offset, length);
                    capture(buffer, offset, length);
                }

                @Override
                public void flush() throws IOException {
                    delegate.flush();
                }

                @Override
                public void close() throws IOException {
                    delegate.close();
                }
            });
        }
        return writer;
    }

    @Override
    public void reset() {
        super.reset();
        clear();
    }

    @Override
    public void resetBuffer() {
        super.resetBuffer();
        clear();
    }

    String capturedBody() {
        if (writer != null) {
            writer.flush();
        }
        return writerUsed
                ? capturedCharacters.toString()
                : capturedBytes.toString(StandardCharsets.UTF_8);
    }

    private void capture(int value) {
        if (capturedBytes.size() < MAX_CAPTURE_BYTES) {
            capturedBytes.write(value);
        }
    }

    private void capture(byte[] buffer, int offset, int length) {
        int remaining = MAX_CAPTURE_BYTES - capturedBytes.size();
        if (remaining > 0) {
            capturedBytes.write(buffer, offset, Math.min(length, remaining));
        }
    }

    private void capture(char[] buffer, int offset, int length) {
        int remaining = MAX_CAPTURE_CHARS - capturedCharacters.length();
        if (remaining > 0) {
            capturedCharacters.append(buffer, offset, Math.min(length, remaining));
        }
    }

    private void clear() {
        capturedBytes.reset();
        capturedCharacters.setLength(0);
    }
}