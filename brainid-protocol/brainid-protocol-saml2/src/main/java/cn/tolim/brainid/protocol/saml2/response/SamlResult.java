package cn.tolim.brainid.protocol.saml2.response;

import java.net.URI;
import java.util.Objects;

public sealed interface SamlResult permits SamlResult.Redirect, SamlResult.PostForm, SamlResult.NoContent {

    record Redirect(URI location) implements SamlResult {

        public Redirect {
            Objects.requireNonNull(location, "location must not be null");
        }
    }

    record PostForm(String html) implements SamlResult {

        public PostForm {
            Objects.requireNonNull(html, "html must not be null");
        }
    }

    record NoContent() implements SamlResult {
    }
}