package org.example.queuecarebackend.common.openapi;

import jakarta.persistence.EntityManagerFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.core.env.Environment;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.ContextConfiguration;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import javax.sql.DataSource;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.Connection;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.datasource.url=jdbc:h2:mem:queuecare_openapi_runtime_test",
                "spring.datasource.driver-class-name=org.h2.Driver",
                "spring.datasource.username=queuecare_openapi_test",
                "spring.datasource.password=openapi_test_only",
                "spring.jpa.hibernate.ddl-auto=create-drop",
                "spring.jpa.show-sql=false",
                "springdoc.api-docs.path=/api-docs",
                "springdoc.swagger-ui.path=/swagger-ui.html",
                "queuecare.jwt.secret=queuecare-openapi-runtime-test-only-signing-key-not-for-production",
                "queuecare.bootstrap-system-admin.email=",
                "queuecare.bootstrap-system-admin.password="
        }
)
@ActiveProfiles("openapi-runtime-test")
@ContextConfiguration(initializers = org.example.queuecarebackend.testsupport.H2DatasourceIsolationGuard.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class OpenApiRuntimeIntegrationTest {
    private static final String H2_URL = "jdbc:h2:mem:queuecare_openapi_runtime_test";
    private static final Pattern HTML_RESOURCE = Pattern.compile(
            "(?i)(?:src|href)\\s*=\\s*[\"']([^\"']+)[\"']"
    );
    private static final Set<String> HTTP_METHODS = Set.of(
            "get", "post", "put", "patch", "delete", "options", "head", "trace"
    );
    private static final Map<String, Set<String>> EXPECTED_QUERY_PARAMETERS = Map.ofEntries(
            Map.entry("GET /api/v1/admin/users", Set.of("page", "size", "sort")),
            Map.entry("GET /api/v1/organizations", Set.of("keyword", "page", "size", "sort")),
            Map.entry("GET /api/v1/facilities", Set.of("keyword", "address", "page", "size", "sort")),
            Map.entry("GET /api/v1/organizations/{organizationId}/facilities",
                    Set.of("keyword", "address", "page", "size", "sort")),
            Map.entry("GET /api/v1/departments", Set.of("keyword", "page", "size", "sort")),
            Map.entry("GET /api/v1/facilities/{facilityId}/departments",
                    Set.of("keyword", "page", "size", "sort")),
            Map.entry("GET /api/v1/patients", Set.of("page", "size", "sort")),
            Map.entry("GET /api/v1/admin/patients", Set.of("page", "size", "sort")),
            Map.entry("GET /api/v1/admin/facilities",
                    Set.of("organizationId", "keyword", "address", "status", "page", "size", "sort")),
            Map.entry("GET /api/v1/admin/organizations/{organizationId}/facilities",
                    Set.of("keyword", "address", "status", "page", "size", "sort")),
            Map.entry("GET /api/v1/admin/departments",
                    Set.of("facilityId", "keyword", "status", "page", "size", "sort")),
            Map.entry("GET /api/v1/admin/facilities/{facilityId}/departments",
                    Set.of("keyword", "status", "page", "size", "sort")),
            Map.entry("GET /api/v1/admin/doctors",
                    Set.of("keyword", "facilityId", "specialtyId", "status", "page", "size", "sort")),
            Map.entry("GET /api/v1/specialties", Set.of("keyword", "page", "size", "sort")),
            Map.entry("GET /api/v1/admin/specialties", Set.of("status", "page", "size", "sort")),
            Map.entry("GET /api/v1/services", Set.of("keyword", "page", "size", "sort")),
            Map.entry("GET /api/v1/admin/services", Set.of("status", "page", "size", "sort")),
            Map.entry("GET /api/v1/admin/facilities/{facilityId}/services", Set.of("status"))
    );
    private static final Set<String> DISCOVERY_COLLECTION_OPERATIONS = Set.of(
            "GET /api/v1/organizations",
            "GET /api/v1/facilities",
            "GET /api/v1/organizations/{organizationId}/facilities",
            "GET /api/v1/departments",
            "GET /api/v1/facilities/{facilityId}/departments"
    );
    private static final Set<String> ERROR_ENVELOPE_PROPERTIES =
            Set.of("success", "message", "data", "errors", "timestamp", "path");
    private static final Set<String> SUCCESS_ENVELOPE_PROPERTIES =
            Set.of("success", "message", "data", "timestamp");

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    @Autowired
    private DataSource dataSource;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Autowired
    private Environment environment;

    @Autowired
    private ObjectMapper objectMapper;

    @LocalServerPort
    private int port;

    @Test
    void servesOpenApiFromAnIsolatedH2Runtime() throws Exception {
        verifyDatasourceIsolationBeforeHttp();

        URI baseUri = URI.create("http://localhost:" + port + "/");
        HttpResponse<String> apiDocsResponse = get(baseUri.resolve("/api-docs"));
        assertThat(apiDocsResponse.statusCode())
                .as("GET /api-docs Content-Type=%s",
                        apiDocsResponse.headers().firstValue("Content-Type").orElse("<missing>"))
                .isEqualTo(200);
        assertThat(apiDocsResponse.headers().firstValue("Content-Type").orElse(""))
                .startsWith("application/json");

        JsonNode openApi = objectMapper.readTree(apiDocsResponse.body());
        assertOpenApiDocument(openApi);
    }

    @Test
    void servesSwaggerUiAndItsReferencedResourcesFromAnIsolatedH2Runtime() throws Exception {
        verifyDatasourceIsolationBeforeHttp();
        URI baseUri = URI.create("http://localhost:" + port + "/");
        assertSwaggerUi(baseUri);
    }

    private void verifyDatasourceIsolationBeforeHttp() throws Exception {
        assertThat(environment.getActiveProfiles()).contains("openapi-runtime-test").doesNotContain("prod");
        assertThat(environment.getProperty("spring.datasource.url")).isEqualTo(H2_URL);
        assertThat(environment.getProperty("spring.datasource.driver-class-name")).isEqualTo("org.h2.Driver");
        assertThat(environment.getProperty("spring.jpa.hibernate.ddl-auto")).isEqualTo("create-drop");
        assertThat(environment.getProperty("springdoc.api-docs.path")).isEqualTo("/api-docs");
        assertThat(environment.getProperty("springdoc.swagger-ui.path")).isEqualTo("/swagger-ui.html");

        try (Connection connection = dataSource.getConnection()) {
            String jdbcUrl = connection.getMetaData().getURL();
            String driverName = connection.getMetaData().getDriverName();
            assertThat(jdbcUrl).startsWith("jdbc:h2:mem:").doesNotContainIgnoringCase("postgres");
            assertThat(driverName).containsIgnoringCase("h2").doesNotContainIgnoringCase("postgres");
        }

        Object hibernateSchemaAction = entityManagerFactory.getProperties().get("hibernate.hbm2ddl.auto");
        assertThat(hibernateSchemaAction).isEqualTo("create-drop");
    }

    private void assertOpenApiDocument(JsonNode openApi) {
        assertThat(openApi.path("info").path("title").asText())
                .isEqualTo("QUEUECARE Hospital Backend API");
        assertThat(openApi.path("info").path("description").asText()).isNotBlank();
        assertThat(openApi.path("info").path("version").asText()).isEqualTo("v1");
        assertThat(openApi.path("security").isMissingNode() || openApi.path("security").isEmpty()).isTrue();

        JsonNode schemes = openApi.path("components").path("securitySchemes");
        JsonNode bearerScheme = schemes.path(OpenApiConfiguration.BEARER_AUTH_SCHEME);
        assertThat(bearerScheme.path("type").asText()).isEqualTo("http");
        assertThat(bearerScheme.path("scheme").asText()).isEqualTo("bearer");
        assertThat(bearerScheme.path("bearerFormat").asText()).isEqualTo("JWT");

        JsonNode schemas = openApi.path("components").path("schemas");
        JsonNode paths = openApi.path("paths");
        assertThat(paths.isObject()).isTrue();

        int operationCount = 0;
        int publicOperationCount = 0;
        int protectedOperationCount = 0;
        int noContentOperationCount = 0;
        JsonNode ownPatientList = null;
        JsonNode adminPatientList = null;
        JsonNode readiness = null;
        Map<String, JsonNode> discoveryOperations = new java.util.LinkedHashMap<>();
        List<String> queryParameterMismatches = new ArrayList<>();

        Iterator<Map.Entry<String, JsonNode>> pathEntries = paths.properties().iterator();
        while (pathEntries.hasNext()) {
            Map.Entry<String, JsonNode> pathEntry = pathEntries.next();
            JsonNode pathItem = pathEntry.getValue();
            Iterator<Map.Entry<String, JsonNode>> methodEntries = pathItem.properties().iterator();
            while (methodEntries.hasNext()) {
                Map.Entry<String, JsonNode> methodEntry = methodEntries.next();
                String method = methodEntry.getKey().toLowerCase(Locale.ROOT);
                if (!HTTP_METHODS.contains(method)) {
                    continue;
                }

                JsonNode operation = methodEntry.getValue();
                String operationName = method.toUpperCase(Locale.ROOT) + " " + pathEntry.getKey();
                assertThat(operation.path("summary").asText()).as(operationName).isNotBlank();
                assertThat(operation.path("description").asText()).as(operationName).isNotBlank();

                JsonNode security = operation.get("security");
                boolean hasBearerRequirement = containsBearerRequirement(security);
                if (hasBearerRequirement) {
                    assertThat(security).hasSize(1);
                    assertThat(security.get(0).size()).isEqualTo(1);
                    assertThat(security.get(0).has(OpenApiConfiguration.BEARER_AUTH_SCHEME)).isTrue();
                    protectedOperationCount++;
                } else {
                    assertThat(security == null || security.isNull() || security.isEmpty())
                            .as(operationName + " must be explicitly public without an operation security requirement")
                            .isTrue();
                    publicOperationCount++;
                }

                assertParameters(operation, pathEntry.getKey(), operationName, queryParameterMismatches);
                assertRequestBody(operation, schemas, operationName);
                int noContentResponses = assertResponses(operation, schemas, operationName);
                noContentOperationCount += noContentResponses;
                operationCount++;

                if (method.equals("get") && pathEntry.getKey().equals("/api/v1/patients")) {
                    ownPatientList = operation;
                }
                if (method.equals("get") && pathEntry.getKey().equals("/api/v1/admin/patients")) {
                    adminPatientList = operation;
                }
                if (DISCOVERY_COLLECTION_OPERATIONS.contains(operationName)) {
                    discoveryOperations.put(operationName, operation);
                }
                if (method.equals("get") && pathEntry.getKey().equals("/api/v1/health/readiness")) {
                    readiness = operation;
                }
            }
        }

        assertThat(operationCount).isEqualTo(91);
        assertThat(publicOperationCount).isEqualTo(13);
        assertThat(protectedOperationCount).isEqualTo(78);
        assertThat(noContentOperationCount).isEqualTo(4);
        assertThat(ownPatientList).isNotNull();
        assertThat(adminPatientList).isNotNull();
        assertPatientPagination(ownPatientList, true, queryParameterMismatches);
        assertPatientPagination(adminPatientList, false, queryParameterMismatches);
        assertThat(discoveryOperations).containsOnlyKeys(DISCOVERY_COLLECTION_OPERATIONS);
        discoveryOperations.forEach((name, operation) ->
                assertDiscoveryPagination(name, operation, queryParameterMismatches));
        assertReadinessResponseSchema(readiness, schemas);
        assertThat(queryParameterMismatches).as("Generated OpenAPI query parameter issues").isEmpty();
    }

    private boolean containsBearerRequirement(JsonNode security) {
        if (security == null || !security.isArray()) {
            return false;
        }
        for (JsonNode requirement : security) {
            if (requirement.has(OpenApiConfiguration.BEARER_AUTH_SCHEME)) {
                return true;
            }
        }
        return false;
    }

    private void assertParameters(
            JsonNode operation,
            String path,
            String operationName,
            List<String> queryParameterMismatches
    ) {
        JsonNode parameters = operation.path("parameters");
        Set<String> actualQueryParameters = new LinkedHashSet<>();
        List<String> actualQueryParameterNames = new ArrayList<>();
        Set<String> expected = EXPECTED_QUERY_PARAMETERS.getOrDefault(operationName, Set.of());
        Matcher pathVariables = Pattern.compile("\\{([^}/]+)}").matcher(path);
        while (pathVariables.find()) {
            String name = pathVariables.group(1);
            assertThat(parameters).anySatisfy(parameter -> {
                assertThat(parameter.path("name").asText()).isEqualTo(name);
                assertThat(parameter.path("in").asText()).isEqualTo("path");
                assertThat(parameter.path("required").asBoolean()).isTrue();
                assertThat(parameter.path("schema").path("format").asText()).isEqualTo("uuid");
            });
        }

        if (parameters.isArray()) {
            for (JsonNode parameter : parameters) {
                if (!"query".equals(parameter.path("in").asText())) {
                    continue;
                }
                String name = parameter.path("name").asText();
                actualQueryParameters.add(name);
                actualQueryParameterNames.add(name);
                if (!expected.contains(name)) {
                    continue;
                }
                if (parameter.path("required").asBoolean()) {
                    queryParameterMismatches.add(operationName + " query parameter " + name + " is required");
                }
                if (!parameter.path("schema").hasNonNull("type")) {
                    queryParameterMismatches.add(
                            operationName + " query parameter " + name + " has no schema type"
                    );
                }
                JsonNode querySchema = parameter.path("schema");
                if ("array".equals(querySchema.path("type").asText())
                        && !"string".equals(querySchema.path("items").path("type").asText())) {
                    queryParameterMismatches.add(
                            operationName + " query parameter " + name + " has no string item schema"
                    );
                }
                if ("array".equals(querySchema.path("type").asText())
                        && !parameter.path("explode").asBoolean()) {
                    queryParameterMismatches.add(
                            operationName + " query parameter " + name + " is not repeatable"
                    );
                }
            }
        }

        if (actualQueryParameterNames.size() != actualQueryParameters.size()) {
            queryParameterMismatches.add(operationName + " has duplicate query parameter definitions");
        }
        if (!actualQueryParameters.equals(expected)) {
            queryParameterMismatches.add(
                    operationName + " expected " + expected + " but was " + actualQueryParameters
            );
        }
    }

    private void assertRequestBody(JsonNode operation, JsonNode schemas, String operationName) {
        JsonNode requestBody = operation.get("requestBody");
        if (requestBody == null) {
            return;
        }

        assertThat(requestBody.path("required").asBoolean())
                .as(operationName + " request body is required")
                .isTrue();
        JsonNode schema = requestBody.path("content").path("application/json").path("schema");
        assertThat(schema.isMissingNode()).as(operationName + " JSON request schema").isFalse();
        assertSchemaReferencesResolve(schema, schemas, operationName + " request");
    }

    private int assertResponses(JsonNode operation, JsonNode schemas, String operationName) {
        JsonNode responses = operation.path("responses");
        assertThat(responses.isObject()).as(operationName + " responses").isTrue();

        int noContentCount = 0;
        Iterator<Map.Entry<String, JsonNode>> responseEntries = responses.properties().iterator();
        while (responseEntries.hasNext()) {
            Map.Entry<String, JsonNode> responseEntry = responseEntries.next();
            String status = responseEntry.getKey();
            JsonNode response = responseEntry.getValue();
            assertThat(response.path("description").asText()).as(operationName + " " + status).isNotBlank();

            if ("204".equals(status)) {
                assertThat(operationName).startsWith("DELETE ");
                assertThat(response.has("content") && !response.path("content").isEmpty())
                        .as(operationName + " 204 must not define a response body")
                        .isFalse();
                noContentCount++;
                continue;
            }

            if (status.matches("2\\d\\d")) {
                JsonNode schema = responseSchema(response, operationName + " " + status);
                assertSchemaReferencesResolve(schema, schemas, operationName + " " + status);
                assertThat(schemaPropertyNames(schema, schemas))
                        .as(operationName + " success envelope")
                        .containsAll(SUCCESS_ENVELOPE_PROPERTIES);
            } else if (status.matches("[45]\\d\\d")) {
                JsonNode schema = responseSchema(response, operationName + " " + status + " error");
                assertSchemaReferencesResolve(schema, schemas, operationName + " " + status);
                assertThat(schemaPropertyNames(schema, schemas))
                        .as(operationName + " " + status + " error envelope")
                        .containsAll(ERROR_ENVELOPE_PROPERTIES);
            }
        }
        return noContentCount;
    }

    private JsonNode responseSchema(JsonNode response, String context) {
        JsonNode content = response.path("content");
        assertThat(content.isObject() && !content.isEmpty()).as(context + " content").isTrue();

        JsonNode jsonSchema = content.path("application/json").path("schema");
        if (!jsonSchema.isMissingNode()) {
            return jsonSchema;
        }

        for (Map.Entry<String, JsonNode> mediaType : content.properties()) {
            JsonNode schema = mediaType.getValue().path("schema");
            if (!schema.isMissingNode()) {
                return schema;
            }
        }
        throw new AssertionError(context + " does not define a response schema");
    }

    private void assertReadinessResponseSchema(JsonNode operation, JsonNode schemas) {
        assertThat(operation).isNotNull();
        JsonNode schema = operation.path("responses").path("200")
                .path("content").path("application/json").path("schema");
        assertThat(schema.isMissingNode()).isFalse();
        assertSchemaReferencesResolve(schema, schemas, "GET /api/v1/health/readiness 200");
        assertThat(schemaPropertyNames(schema, schemas)).containsAll(SUCCESS_ENVELOPE_PROPERTIES);
        assertThat(schema.path("properties").path("data").path("properties").propertyNames())
                .contains("status", "database");
    }

    private void assertSchemaReferencesResolve(JsonNode schema, JsonNode schemas, String context) {
        if (schema.isObject()) {
            JsonNode reference = schema.get("$ref");
            if (reference != null) {
                String ref = reference.asText();
                assertThat(ref).as(context + " schema reference").startsWith("#/components/schemas/");
                String schemaName = ref.substring(ref.lastIndexOf('/') + 1);
                assertThat(schemas.has(schemaName)).as(context + " schema " + schemaName).isTrue();
            }
            for (JsonNode child : schema.values()) {
                assertSchemaReferencesResolve(child, schemas, context);
            }
        } else if (schema.isArray()) {
            for (JsonNode child : schema) {
                assertSchemaReferencesResolve(child, schemas, context);
            }
        }
    }

    private Set<String> schemaPropertyNames(JsonNode schema, JsonNode schemas) {
        Set<String> propertyNames = new LinkedHashSet<>();
        collectSchemaPropertyNames(schema, schemas, propertyNames);
        return propertyNames;
    }

    private void collectSchemaPropertyNames(JsonNode schema, JsonNode schemas, Set<String> propertyNames) {
        if (schema.isObject()) {
            JsonNode reference = schema.get("$ref");
            if (reference != null) {
                String schemaName = reference.asText().substring(reference.asText().lastIndexOf('/') + 1);
                collectSchemaPropertyNames(schemas.path(schemaName), schemas, propertyNames);
                return;
            }

            JsonNode properties = schema.path("properties");
            if (properties.isObject()) {
                propertyNames.addAll(properties.propertyNames());
            }
            for (String composition : List.of("allOf", "oneOf", "anyOf")) {
                JsonNode components = schema.path(composition);
                if (components.isArray()) {
                    for (JsonNode component : components) {
                        collectSchemaPropertyNames(component, schemas, propertyNames);
                    }
                }
            }
        }
    }

    private void assertPatientPagination(JsonNode operation, boolean ownerList, List<String> mismatches) {
        JsonNode page = queryParameter(operation, "page");
        JsonNode size = queryParameter(operation, "size");
        JsonNode sort = queryParameter(operation, "sort");

        assertIntegerParameter(page, 0, "Patient page", mismatches);
        assertIntegerParameter(size, 20, "Patient size", mismatches);
        if (!page.path("description").asText()
                .contains("Negative or malformed values resolve to 0")
                || !page.path("description").asText().contains("repeated values use the first value")) {
            mismatches.add("Patient page parameter does not document its normalization behavior");
        }
        String sizeDescription = size.path("description").asText();
        if (!sizeDescription.contains("Non-positive or malformed values resolve to 20")
                || !sizeDescription.contains("values above 100 are clamped to 100")
                || !sizeDescription.contains("repeated values use the first value")) {
            mismatches.add("Patient size parameter does not document its normalization behavior");
        }
        if (page.path("schema").has("minimum") || page.path("schema").has("maximum")) {
            mismatches.add("Patient page schema unexpectedly declares a minimum or maximum");
        }
        if (size.path("schema").has("minimum") || size.path("schema").has("maximum")) {
            mismatches.add("Patient size schema unexpectedly declares a minimum or maximum");
        }
        if (!"array".equals(sort.path("schema").path("type").asText())
                || !"string".equals(sort.path("schema").path("items").path("type").asText())) {
            mismatches.add("Patient sort schema is not an array of strings");
        }
        if (!List.of("createdAt,asc").equals(readStringArray(sort.path("schema").path("default")))) {
            mismatches.add("Patient sort schema does not document the createdAt,asc default");
        }
        if (!sort.path("explode").asBoolean()) {
            mismatches.add("Patient sort parameter is not repeatable");
        }
        String sortDescription = sort.path("description").asText();
        if (!sortDescription.contains("default is createdAt,asc")) {
            mismatches.add("Patient sort parameter does not document the createdAt,asc default");
        }
        if (ownerList && !sortDescription.contains("repository applies createdAt descending")) {
            mismatches.add("Patient owner sort parameter does not document the repository's primary ordering");
        }
        if (!ownerList && sortDescription.contains("repository applies createdAt descending")) {
            mismatches.add("Admin Patient sort parameter incorrectly documents owner repository ordering");
        }
        if (!sortDescription.contains("Repeatable")) {
            mismatches.add("Patient sort parameter does not document repeated sort values");
        }
    }

    private void assertDiscoveryPagination(String operationName, JsonNode operation, List<String> mismatches) {
        JsonNode page = queryParameter(operation, "page");
        JsonNode size = queryParameter(operation, "size");
        JsonNode sort = queryParameter(operation, "sort");
        JsonNode keyword = queryParameter(operation, "keyword");
        if (!operation.path("description").asText().toLowerCase(Locale.ROOT)
                .contains("unknown query parameters are ignored")) {
            mismatches.add(operationName + " does not document unknown query parameters");
        }

        assertIntegerParameter(page, 0, "Discovery page", mismatches);
        assertIntegerParameter(size, 20, "Discovery size", mismatches);
        if (!page.path("description").asText().contains("minimum 0")
                || !page.path("description").asText().contains("HTTP 400")) {
            mismatches.add(operationName + " page validation is not documented");
        }
        if (!size.path("description").asText().contains("1–100")
                || !size.path("description").asText().contains("HTTP 400")) {
            mismatches.add(operationName + " size validation is not documented");
        }
        if (page.path("schema").path("minimum").asInt(-1) != 0) {
            mismatches.add("Discovery page schema does not declare minimum 0");
        }
        if (size.path("schema").path("minimum").asInt(-1) != 1
                || size.path("schema").path("maximum").asInt(-1) != 100) {
            mismatches.add("Discovery size schema does not declare the 1–100 range");
        }
        if (!"string".equals(sort.path("schema").path("type").asText())
                || !"name,asc".equals(sort.path("schema").path("default").asText())) {
            mismatches.add("Discovery sort schema does not match the documented default");
        }
        Set<String> sortValues = new LinkedHashSet<>(readStringArray(sort.path("schema").path("enum")));
        if (!sortValues.equals(Set.of("name,asc", "name,desc"))) {
            mismatches.add(operationName + " sort enum does not match supported values");
        }
        if (!sort.path("description").asText().contains("HTTP 400")) {
            mismatches.add(operationName + " sort validation is not documented");
        }

        if (!"string".equals(keyword.path("schema").path("type").asText())
                || keyword.path("schema").path("maxLength").asInt(-1) != 150) {
            mismatches.add(operationName + " keyword schema does not match the 150-character contract");
        }
        if (!keyword.path("description").asText().contains("blank is ignored")
                || !keyword.path("description").asText().contains("HTTP 400")) {
            mismatches.add(operationName + " keyword behavior is not documented");
        }
        if (Set.of(
                "GET /api/v1/facilities",
                "GET /api/v1/organizations/{organizationId}/facilities"
        ).contains(operationName)) {
            JsonNode address = queryParameter(operation, "address");
            if (!"string".equals(address.path("schema").path("type").asText())
                    || address.path("schema").path("maxLength").asInt(-1) != 500) {
                mismatches.add(operationName + " address schema does not match the 500-character contract");
            }
            if (!address.path("description").asText().contains("blank is ignored")
                    || !address.path("description").asText().contains("HTTP 400")) {
                mismatches.add(operationName + " address behavior is not documented");
            }
        }
    }

    private List<String> readStringArray(JsonNode value) {
        if (!value.isArray()) {
            return List.of();
        }
        List<String> strings = new ArrayList<>();
        for (JsonNode item : value) {
            strings.add(item.asText());
        }
        return strings;
    }

    private JsonNode queryParameter(JsonNode operation, String name) {
        List<JsonNode> matches = new ArrayList<>();
        for (JsonNode parameter : operation.path("parameters")) {
            if ("query".equals(parameter.path("in").asText())
                    && name.equals(parameter.path("name").asText())) {
                matches.add(parameter);
            }
        }
        assertThat(matches).as("query parameter " + name).hasSize(1);
        return matches.get(0);
    }

    private void assertIntegerParameter(
            JsonNode parameter,
            int defaultValue,
            String label,
            List<String> mismatches
    ) {
        JsonNode schema = parameter.path("schema");
        if (!"integer".equals(schema.path("type").asText())) {
            mismatches.add(label + " schema type is not integer");
        }
        if (!"int32".equals(schema.path("format").asText())) {
            mismatches.add(label + " schema format is not int32");
        }
        if (schema.path("default").asInt(Integer.MIN_VALUE) != defaultValue) {
            mismatches.add(label + " schema default is incorrect");
        }
    }

    private void assertSwaggerUi(URI baseUri) throws Exception {
        URI currentUri = baseUri.resolve("/swagger-ui.html");
        HttpResponse<String> entryResponse = get(currentUri);
        assertThat(entryResponse.statusCode()).isBetween(200, 399);

        HttpResponse<String> htmlResponse = entryResponse;
        int redirects = 0;
        while (htmlResponse.statusCode() >= 300 && htmlResponse.statusCode() < 400) {
            assertThat(redirects++).isLessThan(3);
            String location = htmlResponse.headers().firstValue("Location").orElseThrow();
            URI destination = currentUri.resolve(location);
            assertSameOrigin(baseUri, destination);
            assertThat(destination.getPath()).startsWith("/swagger-ui/");
            currentUri = destination;
            htmlResponse = get(currentUri);
        }

        assertThat(htmlResponse.statusCode()).isBetween(200, 299);
        assertThat(htmlResponse.headers().firstValue("Content-Type").orElse(""))
                .containsIgnoringCase("text/html");

        Set<URI> resources = referencedSwaggerResources(htmlResponse.body(), currentUri, baseUri);
        assertThat(resources).isNotEmpty();
        assertThat(resources).anySatisfy(resource ->
                assertThat(resource.getPath()).endsWith("/swagger-initializer.js"));

        String initializer = null;
        for (URI resource : resources) {
            HttpResponse<String> resourceResponse = get(resource);
            assertThat(resourceResponse.statusCode())
                    .as("Swagger UI resource " + resource.getPath())
                    .isBetween(200, 299);
            assertThat(resourceResponse.headers().firstValue("Content-Type").orElse(""))
                    .as("Swagger UI resource Content-Type")
                    .isNotBlank();
            if (resource.getPath().endsWith("/swagger-initializer.js")) {
                initializer = resourceResponse.body();
            }
        }

        assertThat(initializer).isNotNull().contains("/api-docs");
    }

    private Set<URI> referencedSwaggerResources(String html, URI pageUri, URI baseUri) {
        Set<URI> resources = new LinkedHashSet<>();
        Matcher matcher = HTML_RESOURCE.matcher(html);
        while (matcher.find()) {
            URI resource = pageUri.resolve(matcher.group(1));
            if (sameOrigin(baseUri, resource) && resource.getPath().startsWith("/swagger-ui/")) {
                resources.add(resource);
            }
        }
        return resources;
    }

    private boolean sameOrigin(URI first, URI second) {
        return first.getScheme().equals(second.getScheme())
                && first.getHost().equals(second.getHost())
                && first.getPort() == second.getPort();
    }

    private void assertSameOrigin(URI expectedOrigin, URI actual) {
        assertThat(sameOrigin(expectedOrigin, actual)).isTrue();
    }

    private HttpResponse<String> get(URI uri) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(uri).GET().build();
        return HTTP.send(request, HttpResponse.BodyHandlers.ofString());
    }

}
