package cn.tolim.brainid.protocol.saml2.web;

import java.util.Objects;

import cn.tolim.brainid.protocol.saml2.metadata.SamlMetadataService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public final class SamlMetadataController {

    private static final MediaType SAML_METADATA = MediaType.parseMediaType("application/samlmetadata+xml");

    private final SamlMetadataService metadataService;

    public SamlMetadataController(SamlMetadataService metadataService) {
        this.metadataService = Objects.requireNonNull(metadataService, "metadataService must not be null");
    }

    @GetMapping("/metadata")
    public ResponseEntity<String> metadata() {
        return ResponseEntity.ok()
                .contentType(SAML_METADATA)
                .body(metadataService.metadata());
    }
}