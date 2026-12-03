package cn.tolim.brainid.platform.sdk.manifest;

import cn.tolim.brainid.platform.sdk.manifest.model.BrainIdManifest;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

public final class BrainIdManifestServlet extends HttpServlet {

    public static final String MANIFEST_PATH = "/.well-known/brainid-manifest";

    private final BrainIdManifest manifest;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public BrainIdManifestServlet(BrainIdManifest manifest) {
        if (manifest == null) {
            throw new IllegalArgumentException("manifest is required");
        }
        this.manifest = manifest;
    }

    public BrainIdManifest manifest() {
        return manifest;
    }

    @Override
    protected void doGet(
            HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");
        objectMapper.writeValue(response.getOutputStream(), manifest);
    }
}
