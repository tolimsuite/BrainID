package cn.tolim.brainid.protocol.saml2.web;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import cn.tolim.brainid.protocol.saml2.response.SamlResult;

final class SamlHttpResult {

    static final MediaType HTML = MediaType.parseMediaType("text/html;charset=UTF-8");
    static final MediaType XML = MediaType.parseMediaType("application/xml;charset=UTF-8");

    static ResponseEntity<String> render(SamlResult result) {
        return switch (result) {
            case SamlResult.PostForm postForm -> ResponseEntity.ok()
                    .contentType(HTML)
                    .cacheControl(CacheControl.noStore())
                    .body(postForm.html());
            case SamlResult.Redirect redirect -> ResponseEntity.status(HttpStatus.FOUND)
                    .location(redirect.location())
                    .cacheControl(CacheControl.noStore())
                    .build();
            case SamlResult.NoContent noContent -> ResponseEntity.noContent()
                    .cacheControl(CacheControl.noStore())
                    .build();
        };
    }

    private SamlHttpResult() {
    }
}