package cn.tolim.brainid.apidocs;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OpenApiDocumentMergerTest {

    private static final String PREFIX = "/apis/example.test/v1alpha1";
    private static final String VERSION = "1.2.3";

    private final ObjectMapper mapper = new ObjectMapper();
    private final OpenApiDocumentMerger merger = new OpenApiDocumentMerger(mapper);

    @TempDir
    Path temporaryDirectory;

    @Test
    void keepsOnlyPrefixedPathsAndMakesOperationIdsUnique() throws IOException {
        Path management = write("management.json", """
                {
                  "openapi": "3.0.1",
                  "paths": {
                    "/users": {
                      "get": {"operationId": "list", "responses": {"200": {"description": "OK"}}}
                    },
                    "/internal": {
                      "get": {"operationId": "internal", "responses": {"200": {"description": "OK"}}}
                    },
                    "/apis/example.test/v1alpha1/apis/example.test/v1alpha1/repeated": {
                      "get": {"operationId": "repeated", "responses": {"200": {"description": "OK"}}}
                    }
                  }
                }
                """);
        Path oauth = write("oauth.json", """
                {
                  "openapi": "3.0.1",
                  "paths": {
                    "/apis/example.test/v1alpha1/users": {
                      "get": {"operationId": "list", "responses": {"200": {"description": "OK"}}}
                    },
                    "/apis/example.test/v1alpha1/tokens": {
                      "post": {"operationId": "list", "responses": {"200": {"description": "OK"}}}
                    }
                  }
                }
                """);

        Path output = temporaryDirectory.resolve("openapi.json");
        merger.merge(output, List.of(management, oauth), PREFIX, VERSION);

        JsonNode document = mapper.readTree(Files.readString(output));
        List<String> pathNames = document.path("paths").properties().stream()
                .map(Map.Entry::getKey)
                .toList();
        assertThat(pathNames).containsExactly(PREFIX + "/tokens", PREFIX + "/users");
        assertThat(document.path("paths").path(PREFIX + "/users").path("get").path("operationId").asText())
                .isEqualTo("list_2");
        assertThat(document.path("paths").path(PREFIX + "/tokens").path("post").path("operationId").asText())
                .isEqualTo("list");
    }

    @Test
    void mergesCompatibleSchemaDefinitions() throws IOException {
        Path management = write("management.json", """
                {
                  "openapi": "3.0.1",
                  "paths": {
                    "/apis/example.test/v1alpha1/users": {
                      "get": {
                        "operationId": "list",
                        "responses": {
                          "200": {
                            "description": "OK",
                            "content": {
                              "application/json": {
                                "schema": {"$ref": "#/components/schemas/Result"}
                              }
                            }
                          }
                        }
                      }
                    }
                  },
                  "components": {
                    "schemas": {
                      "Result": {"type": "object", "properties": {"data": {}}}
                    }
                  }
                }
                """);
        Path oauth = write("oauth.json", """
                {
                  "openapi": "3.0.1",
                  "components": {
                    "schemas": {
                      "Result": {"type": "object", "properties": {"data": {"type": "object"}}}
                    }
                  }
                }
                """);

        Path output = temporaryDirectory.resolve("openapi.json");
        merger.merge(output, List.of(management, oauth), PREFIX, VERSION);

        JsonNode document = mapper.readTree(Files.readString(output));
        assertThat(document.path("components").path("schemas").path("Result")
                .path("properties").path("data").path("type").asText())
                .isEqualTo("object");
    }

    @Test
    void rejectsConflictingOperationDefinitions() throws IOException {
        Path management = write("management.json", """
                {
                  "openapi": "3.0.1",
                  "paths": {
                    "/apis/example.test/v1alpha1/users": {
                      "get": {"operationId": "list", "summary": "Management", "responses": {}}
                    }
                  }
                }
                """);
        Path oauth = write("oauth.json", """
                {
                  "openapi": "3.0.1",
                  "paths": {
                    "/apis/example.test/v1alpha1/users": {
                      "get": {"operationId": "list", "summary": "OAuth", "responses": {}}
                    }
                  }
                }
                """);

        Path output = temporaryDirectory.resolve("openapi.json");
        assertThatThrownBy(() -> merger.merge(output, List.of(management, oauth), PREFIX, VERSION))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Conflicting get operation");
    }

    @Test
    void renamesConflictingSchemasFromLaterDocuments() throws IOException {
        Path management = write("management.json", """
                {
                  "openapi": "3.0.1",
                  "paths": {
                    "/apis/example.test/v1alpha1/management-result": {
                      "get": {
                        "operationId": "managementResult",
                        "responses": {
                          "200": {
                            "description": "OK",
                            "content": {
                              "application/json": {
                                "schema": {"$ref": "#/components/schemas/Result"}
                              }
                            }
                          }
                        }
                      }
                    }
                  },
                  "components": {
                    "schemas": {
                      "Result": {"type": "object", "properties": {"name": {"type": "string"}}}
                    }
                  }
                }
                """);
        Path oauth = write("oauth.json", """
                {
                  "openapi": "3.0.1",
                  "paths": {
                    "/apis/example.test/v1alpha1/result": {
                      "get": {
                        "operationId": "result",
                        "responses": {
                          "200": {
                            "description": "OK",
                            "content": {
                              "application/json": {
                                "schema": {"$ref": "#/components/schemas/Result"}
                              }
                            }
                          }
                        }
                      }
                    }
                  },
                  "components": {
                    "schemas": {
                      "Result": {"type": "object", "properties": {"code": {"type": "integer"}}}
                    }
                  }
                }
                """);

        Path output = temporaryDirectory.resolve("openapi.json");
        merger.merge(output, List.of(management, oauth), PREFIX, VERSION);

        JsonNode document = mapper.readTree(Files.readString(output));
        List<String> schemaNames = document.path("components").path("schemas").properties()
                .stream()
                .map(Map.Entry::getKey)
                .toList();
        assertThat(schemaNames).contains("Result", "OAuthResult");
        assertThat(document.path("paths").path(PREFIX + "/result").path("get")
                .path("responses").path("200").path("content").path("application/json")
                .path("schema").path("$ref").asText())
                .isEqualTo("#/components/schemas/OAuthResult");
    }

    @Test
    void writesTheDocumentDeterministically() throws IOException {
        Path management = write("management.json", """
                {
                  "openapi": "3.0.1",
                  "paths": {
                    "/apis/example.test/v1alpha1/zeta": {
                      "get": {"operationId": "zeta", "responses": {"200": {"description": "OK"}}}
                    },
                    "/apis/example.test/v1alpha1/alpha": {
                      "get": {"operationId": "alpha", "responses": {"200": {"description": "OK"}}}
                    }
                  }
                }
                """);
        Path oauth = write("oauth.json", """
                {"openapi": "3.0.1", "paths": {}}
                """);

        Path first = temporaryDirectory.resolve("first.json");
        Path second = temporaryDirectory.resolve("second.json");
        merger.merge(first, List.of(management, oauth), PREFIX, VERSION);
        merger.merge(second, List.of(management, oauth), PREFIX, VERSION);

        assertThat(Files.readString(first)).isEqualTo(Files.readString(second));
        assertThat(Files.readString(first)).endsWith("\n");
    }

    private Path write(String name, String content) throws IOException {
        Path file = temporaryDirectory.resolve(name);
        Files.writeString(file, content);
        return file;
    }
}
