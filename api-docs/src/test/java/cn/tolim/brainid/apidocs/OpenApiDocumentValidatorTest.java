package cn.tolim.brainid.apidocs;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OpenApiDocumentValidatorTest {

    private static final String PREFIX = "/apis/example.test/v1alpha1";
    private static final String VERSION = "1.2.3";

    private final ObjectMapper mapper = new ObjectMapper();
    private final OpenApiDocumentValidator validator = new OpenApiDocumentValidator(mapper);

    @TempDir
    Path temporaryDirectory;

    @Test
    void acceptsAValidDocument() throws IOException {
        Path document = write(validDocument());

        assertThatCode(() -> validator.validate(document, PREFIX, VERSION))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsPathsOutsideTheApiPrefix() throws IOException {
        ObjectNode document = validDocument();
        ObjectNode paths = (ObjectNode) document.path("paths");
        JsonNode path = paths.remove(PREFIX + "/users");
        paths.set("/users", path);
        Path file = write(document);

        assertThatThrownBy(() -> validator.validate(file, PREFIX, VERSION))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Path outside");
    }

    @Test
    void rejectsRepeatedApiPrefixes() throws IOException {
        ObjectNode document = validDocument();
        ObjectNode paths = (ObjectNode) document.path("paths");
        JsonNode path = paths.remove(PREFIX + "/users");
        paths.set(PREFIX + PREFIX + "/users", path);
        Path file = write(document);

        assertThatThrownBy(() -> validator.validate(file, PREFIX, VERSION))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Path repeats");
    }

    @Test
    void rejectsDuplicateOperationIds() throws IOException {
        ObjectNode document = validDocument();
        ((ObjectNode) document.path("paths").path(PREFIX + "/users/{id}").path("get"))
                .put("operationId", "listUsers");
        Path file = write(document);

        assertThatThrownBy(() -> validator.validate(file, PREFIX, VERSION))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Duplicate operationId");
    }

    @Test
    void rejectsMissingPathParameters() throws IOException {
        ObjectNode document = validDocument();
        ObjectNode operation = (ObjectNode) document.path("paths")
                .path(PREFIX + "/users/{id}").path("get");
        operation.remove("parameters");
        Path file = write(document);

        assertThatThrownBy(() -> validator.validate(file, PREFIX, VERSION))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Missing path parameters");
    }

    @Test
    void rejectsNonChineseTags() throws IOException {
        ObjectNode document = validDocument();
        ((ObjectNode) document.path("paths").path(PREFIX + "/users").path("get"))
                .putArray("tags").add("accounts-controller");
        Path file = write(document);

        assertThatThrownBy(() -> validator.validate(file, PREFIX, VERSION))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Operation tag must be Chinese");
    }

    @Test
    void rejectsUnresolvedSchemaReferences() throws IOException {        ObjectNode document = validDocument();
        ObjectNode operation = (ObjectNode) document.path("paths")
                .path(PREFIX + "/users").path("get");
        ObjectNode schema = (ObjectNode) operation.path("responses").path("200")
                .path("content").path("application/json").path("schema");
        schema.put("$ref", "#/components/schemas/Missing");
        Path file = write(document);

        assertThatThrownBy(() -> validator.validate(file, PREFIX, VERSION))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Unresolved schema references");
    }

    @Test
    void rejectsUnreferencedSchemas() throws IOException {
        ObjectNode document = validDocument();
        ((ObjectNode) document.path("components").path("schemas"))
                .putObject("Orphan").put("type", "object");
        Path file = write(document);

        assertThatThrownBy(() -> validator.validate(file, PREFIX, VERSION))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Unreferenced schemas");
    }

    private ObjectNode validDocument() throws IOException {
        return (ObjectNode) mapper.readTree("""
                {
                  "openapi": "3.0.1",
                  "info": {"title": "BrainID", "version": "1.2.3"},
                  "paths": {
                    "/apis/example.test/v1alpha1/users": {
                      "get": {
                        "operationId": "listUsers",
                        "responses": {
                          "200": {
                            "description": "OK",
                            "content": {
                              "application/json": {
                                "schema": {"$ref": "#/components/schemas/User"}
                              }
                            }
                          }
                        }
                      }
                    },
                    "/apis/example.test/v1alpha1/users/{id}": {
                      "get": {
                        "operationId": "getUser",
                        "parameters": [
                          {"name": "id", "in": "path", "required": true, "schema": {"type": "string"}}
                        ],
                        "responses": {"200": {"description": "OK"}}
                      }
                    }
                  },
                  "components": {
                    "schemas": {
                      "User": {"type": "object"}
                    }
                  }
                }
                """);
    }

    private Path write(ObjectNode document) throws IOException {
        Path file = temporaryDirectory.resolve("apis_api_v1alpha1.json");
        Files.writeString(file, mapper.writerWithDefaultPrettyPrinter().writeValueAsString(document));
        return file;
    }
}
