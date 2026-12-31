package org.example.queuecarebackend.common.openapi;

import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.parameters.RequestBody;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.example.queuecarebackend.common.health.HealthController;
import org.example.queuecarebackend.department.controller.DepartmentAdminController;
import org.example.queuecarebackend.department.controller.DepartmentController;
import org.example.queuecarebackend.department.controller.FacilityDepartmentController;
import org.example.queuecarebackend.doctor.controller.DoctorAdminController;
import org.example.queuecarebackend.doctor.controller.DoctorScheduleController;
import org.example.queuecarebackend.doctor.controller.DoctorSelfController;
import org.example.queuecarebackend.doctor.controller.DoctorServiceController;
import org.example.queuecarebackend.facility.controller.FacilityAdminController;
import org.example.queuecarebackend.facility.controller.FacilityController;
import org.example.queuecarebackend.facilityservice.controller.FacilityServiceController;
import org.example.queuecarebackend.identity.controller.AdminUserController;
import org.example.queuecarebackend.identity.controller.AuthController;
import org.example.queuecarebackend.medicalservice.controller.MedicalServiceController;
import org.example.queuecarebackend.patient.controller.AdminPatientProfileController;
import org.example.queuecarebackend.patient.controller.PatientProfileController;
import org.example.queuecarebackend.organization.controller.OrganizationController;
import org.example.queuecarebackend.specialty.controller.SpecialtyController;
import org.junit.jupiter.api.Test;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.method.HandlerMethod;

import jakarta.validation.Valid;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class OpenApiConfigurationTest {
    private static final List<Class<?>> CONTROLLERS = List.of(
            HealthController.class,
            AuthController.class,
            AdminUserController.class,
            OrganizationController.class,
            FacilityController.class,
            DepartmentController.class,
            FacilityDepartmentController.class,
            PatientProfileController.class,
            AdminPatientProfileController.class,
            FacilityAdminController.class,
            DepartmentAdminController.class,
            DoctorAdminController.class,
            DoctorScheduleController.class,
            DoctorSelfController.class,
            DoctorServiceController.class,
            SpecialtyController.class,
            MedicalServiceController.class,
            FacilityServiceController.class
    );

    private final OpenApiConfiguration configuration = new OpenApiConfiguration();

    @Test
    void declaresApiMetadataAndBearerJwtWithoutServerUrlOrGlobalSecurity() {
        var openApi = configuration.queueCareOpenApi();
        var scheme = openApi.getComponents().getSecuritySchemes()
                .get(OpenApiConfiguration.BEARER_AUTH_SCHEME);

        assertThat(openApi.getInfo().getTitle()).isEqualTo("QUEUECARE Hospital Backend API");
        assertThat(openApi.getInfo().getDescription()).isNotBlank();
        assertThat(openApi.getInfo().getVersion()).isEqualTo("v1");
        assertThat(openApi.getServers()).isNullOrEmpty();
        assertThat(openApi.getSecurity()).isNullOrEmpty();
        assertThat(scheme.getType()).isEqualTo(SecurityScheme.Type.HTTP);
        assertThat(scheme.getScheme()).isEqualTo("bearer");
        assertThat(scheme.getBearerFormat()).isEqualTo("JWT");
    }

    @Test
    void keepsConfiguredOpenApiAndSwaggerUiPaths() throws IOException {
        List<String> applicationProperties = Files.readAllLines(
                Path.of("src", "main", "resources", "application.properties")
        );

        assertThat(applicationProperties)
                .contains("springdoc.api-docs.path=/api-docs", "springdoc.swagger-ui.path=/swagger-ui.html");
    }

    @Test
    void readinessDocumentationAddsJsonMediaTypeWhenSpringdocDoesNotProvideIt() throws Exception {
        Method readiness = HealthController.class.getDeclaredMethod("readiness");
        var response = new io.swagger.v3.oas.models.responses.ApiResponse()
                .content(new Content().addMediaType("application/problem+json", new MediaType()));
        Operation operation = new Operation().responses(
                new io.swagger.v3.oas.models.responses.ApiResponses().addApiResponse("200", response)
        );

        configuration.queueCareOperationCustomizer().customize(
                operation,
                new HandlerMethod(mock(HealthController.class), readiness)
        );

        Content content = operation.getResponses().get("200").getContent();
        assertThat(content).containsKey("application/problem+json");
        assertThat(content.get("application/json").getSchema().getProperties())
                .containsKeys("success", "message", "data", "timestamp");
        assertThat(((Schema<?>) content.get("application/json").getSchema()
                .getProperties().get("data")).getProperties())
                .containsKeys("status", "database");
    }

    @Test
    void documentsSecurityForEveryExistingControllerOperation() throws Exception {
        var customizer = configuration.queueCareOperationCustomizer();
        int operationCount = 0;
        int publicCount = 0;
        int protectedCount = 0;

        for (Class<?> controller : CONTROLLERS) {
            RequestMapping controllerMapping = AnnotatedElementUtils.findMergedAnnotation(
                    controller, RequestMapping.class
            );
            String[] basePaths = controllerMapping == null || controllerMapping.path().length == 0
                    ? new String[]{""}
                    : controllerMapping.path();

            for (Method method : controller.getDeclaredMethods()) {
                RequestMapping requestMapping = AnnotatedElementUtils.findMergedAnnotation(
                        method, RequestMapping.class
                );
                if (requestMapping == null) {
                    continue;
                }

                String[] methodPaths = requestMapping.path().length == 0
                        ? new String[]{""}
                        : requestMapping.path();
                for (String basePath : basePaths) {
                    for (String methodPath : methodPaths) {
                        String path = basePath + methodPath;
                        boolean expectedPublic = isExpectedPublic(controller, method, path);
                        Operation operation = operationFor(customizer, controller, method);

                        assertThat(operation.getSummary()).isNotBlank();
                        assertThat(operation.getDescription()).isNotBlank();
                        assertQueryParameters(operation, controller, method);
                        int expectedSuccess = expectedSuccessStatus(method, requestMapping);
                        assertThat(operation.getResponses())
                                .as("%s#%s", controller.getSimpleName(), method.getName())
                                .containsKey(Integer.toString(expectedSuccess));
                        if (expectedSuccess == 204) {
                            assertThat(operation.getResponses().get("204").getContent()).isNull();
                        } else if (!(controller == HealthController.class
                                && method.getName().equals("readiness"))) {
                            assertThat(operation.getResponses().get(Integer.toString(expectedSuccess))
                                    .getContent().get("application/json").getSchema().get$ref())
                                    .isEqualTo("#/components/schemas/ResponseForDocumentationTest");
                        }
                        if (controller == HealthController.class && method.getName().equals("readiness")) {
                            Schema<?> responseSchema = operation.getResponses().get("200").getContent()
                                    .get("application/json").getSchema();
                            assertThat(responseSchema.getProperties().get("data")).isInstanceOf(Schema.class);
                            assertThat(((Schema<?>) responseSchema.getProperties().get("data")).getProperties())
                                    .containsKeys("status", "database");
                        }
                        if (path.contains("{")) {
                            assertThat(operation.getParameters())
                                    .anySatisfy(parameter -> {
                                        if ("path".equals(parameter.getIn())) {
                                            assertThat(parameter.getRequired()).isTrue();
                                            assertThat(parameter.getSchema().getFormat()).isEqualTo("uuid");
                                        }
                                    });
                        }
                        for (String errorStatus : List.of("400", "401", "403", "404", "409", "500", "503")) {
                            var error = operation.getResponses().get(errorStatus);
                            if (error != null) {
                                assertThat(error.getContent().get("application/json").getSchema().getProperties())
                                        .containsKeys("success", "message", "data", "errors", "timestamp", "path");
                            }
                        }

                        var requestBodyParameter = Arrays.stream(method.getParameters())
                                .filter(parameter -> parameter.isAnnotationPresent(
                                        org.springframework.web.bind.annotation.RequestBody.class))
                                .findFirst();
                        if (requestBodyParameter.isPresent()) {
                            Class<?> dtoType = requestBodyParameter.get().getType();
                            assertThat(requestBodyParameter.get().isAnnotationPresent(Valid.class)).isTrue();
                            assertThat(operation.getRequestBody()).isNotNull();
                            assertThat(operation.getRequestBody().getRequired()).isTrue();
                            assertThat(operation.getRequestBody().getDescription()).contains(dtoType.getSimpleName());
                            assertThat(operation.getRequestBody().getContent().get("application/json")
                                    .getSchema().get$ref())
                                    .isEqualTo("#/components/schemas/" + dtoType.getSimpleName());
                        }

                        if (expectedPublic) {
                            assertThat(operation.getSecurity())
                                    .as("%s %s should be explicitly public", requestMapping.method(), path)
                                    .isEmpty();
                            publicCount++;
                        } else {
                            assertThat(operation.getSecurity())
                                    .as("%s %s should require bearer JWT", requestMapping.method(), path)
                                    .hasSize(1);
                            assertThat(operation.getSecurity().get(0))
                                    .containsKey(OpenApiConfiguration.BEARER_AUTH_SCHEME);
                            assertThat(operation.getDescription()).contains("Authorization:");
                            protectedCount++;
                        }
                        operationCount++;
                    }
                }
            }
        }

        assertThat(operationCount).isEqualTo(91);
        assertThat(publicCount).isEqualTo(13);
        assertThat(protectedCount).isEqualTo(78);
    }

    private Operation operationFor(
            org.springdoc.core.customizers.OperationCustomizer customizer,
            Class<?> controller,
            Method method
    ) {
        Operation operation = new Operation();
        Class<?> requestDto = Arrays.stream(method.getParameters())
                .filter(parameter -> parameter.isAnnotationPresent(
                        org.springframework.web.bind.annotation.RequestBody.class))
                .map(java.lang.reflect.Parameter::getType)
                .findFirst()
                .orElse(null);
        if (requestDto != null) {
            operation.setRequestBody(new RequestBody().required(true).content(
                    new Content().addMediaType(
                            "application/json",
                            new MediaType().schema(new Schema<>().$ref(
                                    "#/components/schemas/" + requestDto.getSimpleName()
                            ))
                    )
            ));
        }
        operation.setResponses(new io.swagger.v3.oas.models.responses.ApiResponses().addApiResponse(
                "200",
                new io.swagger.v3.oas.models.responses.ApiResponse().content(
                        new Content().addMediaType(
                                "application/json",
                                new MediaType().schema(new Schema<>().$ref(
                                        "#/components/schemas/ResponseForDocumentationTest"
                                ))
                        )
                )
        ));
        for (var parameter : method.getParameters()) {
            if (MultiValueMap.class.isAssignableFrom(parameter.getType())) {
                operation.addParametersItem(new Parameter()
                        .name("queryParameters")
                        .in("query")
                        .schema(new Schema<>().type("object")));
            } else if (Pageable.class.isAssignableFrom(parameter.getType())) {
                operation.addParametersItem(new Parameter()
                        .name("pageable")
                        .in("query")
                        .schema(new Schema<>().type("object")));
            }
        }
        return customizer.customize(operation, new HandlerMethod(mock(controller), method));
    }

    private int expectedSuccessStatus(Method method, RequestMapping mapping) {
        if (Arrays.asList(mapping.method()).contains(RequestMethod.DELETE)) {
            return 204;
        }
        if (Arrays.asList(mapping.method()).contains(RequestMethod.POST)
                && (Set.of("register").contains(method.getName())
                || method.getName().startsWith("create")
                || method.getName().startsWith("add"))) {
            return 201;
        }
        return 200;
    }

    private void assertQueryParameters(Operation operation, Class<?> controller, Method method) {
        Set<String> expected = Set.of();
        if (controller == AdminUserController.class && method.getName().equals("findAll")) {
            expected = Set.of("page", "size", "sort");
        } else if (controller == OrganizationController.class && method.getName().equals("findAll")) {
            expected = Set.of("keyword", "page", "size", "sort");
        } else if (controller == FacilityController.class
                && Set.of("findAll", "findByOrganization").contains(method.getName())) {
            expected = Set.of("keyword", "address", "page", "size", "sort");
        } else if ((controller == DepartmentController.class && method.getName().equals("findAll"))
                || (controller == org.example.queuecarebackend.department.controller.FacilityDepartmentController.class
                && method.getName().equals("findByFacility"))) {
            expected = Set.of("keyword", "page", "size", "sort");
        } else if (controller == DoctorAdminController.class && method.getName().equals("list")) {
            expected = Set.of("keyword", "facilityId", "specialtyId", "status", "page", "size", "sort");
        } else if ((controller == SpecialtyController.class && method.getName().equals("publicList"))
                || (controller == MedicalServiceController.class && method.getName().equals("listPublic"))) {
            expected = Set.of("keyword", "page", "size", "sort");
        } else if ((controller == SpecialtyController.class && method.getName().equals("adminList"))
                || (controller == MedicalServiceController.class && method.getName().equals("listAdmin"))) {
            expected = Set.of("status", "page", "size", "sort");
        } else if (controller == FacilityServiceController.class && method.getName().equals("list")) {
            expected = Set.of("status");
        } else if (controller == FacilityAdminController.class && method.getName().equals("findAll")) {
            expected = Set.of("organizationId", "keyword", "address", "status", "page", "size", "sort");
        } else if (controller == FacilityAdminController.class
                && method.getName().equals("findByOrganization")) {
            expected = Set.of("keyword", "address", "status", "page", "size", "sort");
        } else if (controller == DepartmentAdminController.class && method.getName().equals("findAll")) {
            expected = Set.of("facilityId", "keyword", "status", "page", "size", "sort");
        } else if (controller == DepartmentAdminController.class && method.getName().equals("findByFacility")) {
            expected = Set.of("keyword", "status", "page", "size", "sort");
        } else if ((controller == PatientProfileController.class || controller == AdminPatientProfileController.class)
                && method.getName().equals("findAll")) {
            expected = Set.of("page", "size", "sort");
        }

        List<Parameter> queryParameters = operation.getParameters() == null
                ? List.of()
                : operation.getParameters().stream()
                .filter(parameter -> "query".equals(parameter.getIn()))
                .toList();
        List<String> actualNames = queryParameters.stream().map(Parameter::getName).toList();
        assertThat(actualNames).doesNotHaveDuplicates();
        assertThat(Set.copyOf(actualNames)).isEqualTo(expected);

        for (Parameter parameter : queryParameters) {
            assertThat(parameter.getRequired()).isFalse();
            assertThat(parameter.getSchema()).isNotNull();
            assertThat(parameter.getSchema().getTypes()).isNotNull().isNotEmpty();
            if (parameter.getSchema().getTypes().contains("array")) {
                assertThat(parameter.getExplode()).isTrue();
                assertThat(parameter.getSchema().getItems().getTypes()).containsExactly("string");
            }
            if (Set.of("keyword", "address").contains(parameter.getName())) {
                assertThat(parameter.getSchema().getTypes()).containsExactly("string");
                assertThat(parameter.getSchema().getMaxLength()).isEqualTo(
                        "keyword".equals(parameter.getName()) ? 150 : 500
                );
            }
        }

        if (controller == OrganizationController.class && method.getName().equals("findAll")
                || controller == FacilityController.class
                && Set.of("findAll", "findByOrganization").contains(method.getName())
                || controller == DepartmentController.class && method.getName().equals("findAll")
                || controller == org.example.queuecarebackend.department.controller.FacilityDepartmentController.class
                && method.getName().equals("findByFacility")) {
            assertDiscoveryParameters(operation, queryParameters);
        }

        if ((controller == PatientProfileController.class || controller == AdminPatientProfileController.class)
                && method.getName().equals("findAll")) {
            Parameter page = queryParameter(queryParameters, "page");
            Parameter size = queryParameter(queryParameters, "size");
            Parameter sort = queryParameter(queryParameters, "sort");
            assertThat(page.getSchema().getTypes()).containsExactly("integer");
            assertThat(page.getSchema().getFormat()).isEqualTo("int32");
            assertThat(page.getSchema().getDefault()).isEqualTo(0);
            assertThat(page.getSchema().getMinimum()).isNull();
            assertThat(page.getSchema().getMaximum()).isNull();
            assertThat(page.getDescription()).contains(
                    "default 0",
                    "Negative or malformed values resolve to 0",
                    "repeated values use the first value"
            );
            assertThat(size.getSchema().getTypes()).containsExactly("integer");
            assertThat(size.getSchema().getFormat()).isEqualTo("int32");
            assertThat(size.getSchema().getDefault()).isEqualTo(20);
            assertThat(size.getSchema().getMinimum()).isNull();
            assertThat(size.getSchema().getMaximum()).isNull();
            assertThat(size.getDescription()).contains(
                    "default 20",
                    "Non-positive or malformed values resolve to 20",
                    "values above 100 are clamped to 100",
                    "repeated values use the first value"
            );
            assertThat(sort.getSchema().getTypes()).containsExactly("array");
            assertThat(sort.getSchema().getItems().getTypes()).containsExactly("string");
            assertThat(sort.getSchema().getDefault()).isEqualTo(List.of("createdAt,asc"));
            assertThat(sort.getExplode()).isTrue();
            assertThat(sort.getDescription()).contains("Repeatable", "default is createdAt,asc");
            if (controller == PatientProfileController.class) {
                assertThat(sort.getDescription()).contains("repository applies createdAt descending");
            } else {
                assertThat(sort.getDescription()).doesNotContain("repository applies createdAt descending");
            }
        }
    }

    private void assertDiscoveryParameters(Operation operation, List<Parameter> parameters) {
        Parameter page = queryParameter(parameters, "page");
        Parameter size = queryParameter(parameters, "size");
        Parameter sort = queryParameter(parameters, "sort");
        Parameter keyword = queryParameter(parameters, "keyword");
        assertThat(page.getSchema().getTypes()).containsExactly("integer");
        assertThat(page.getSchema().getFormat()).isEqualTo("int32");
        assertThat(page.getSchema().getDefault()).isEqualTo(0);
        assertThat(page.getSchema().getMinimum()).isEqualByComparingTo("0");
        assertThat(page.getDescription()).contains("default 0", "minimum 0", "HTTP 400");
        assertThat(size.getSchema().getTypes()).containsExactly("integer");
        assertThat(size.getSchema().getFormat()).isEqualTo("int32");
        assertThat(size.getSchema().getDefault()).isEqualTo(20);
        assertThat(size.getSchema().getMinimum()).isEqualByComparingTo("1");
        assertThat(size.getSchema().getMaximum()).isEqualByComparingTo("100");
        assertThat(size.getDescription()).contains("default 20", "1–100", "HTTP 400");
        assertThat(sort.getSchema().getTypes()).containsExactly("string");
        assertThat(sort.getSchema().getDefault()).isEqualTo("name,asc");
        assertThat(sort.getSchema().getEnum()).containsExactlyInAnyOrder("name,asc", "name,desc");
        assertThat(sort.getDescription()).contains("name,asc", "name,desc", "default name,asc", "HTTP 400");
        assertThat(keyword.getDescription()).contains("blank is ignored", "150 characters", "HTTP 400");
        assertThat(operation.getDescription()).containsIgnoringCase("Unknown query parameters are ignored");

        List<Parameter> addressParameters = parameters.stream()
                .filter(parameter -> "address".equals(parameter.getName()))
                .toList();
        if (!addressParameters.isEmpty()) {
            assertThat(addressParameters).hasSize(1);
            assertThat(addressParameters.get(0).getDescription())
                    .contains("blank is ignored", "500 characters", "HTTP 400");
        }
    }

    private Parameter queryParameter(List<Parameter> parameters, String name) {
        return parameters.stream()
                .filter(parameter -> name.equals(parameter.getName()))
                .findFirst()
                .orElseThrow();
    }

    private boolean isExpectedPublic(Class<?> controller, Method method, String path) {
        if (controller == HealthController.class) {
            return true;
        }
        if ((controller == SpecialtyController.class && method.getName().equals("publicList"))
                || (controller == MedicalServiceController.class && method.getName().equals("listPublic"))) {
            return true;
        }
        if (controller == AuthController.class) {
            return Set.of("register", "login", "refresh").contains(method.getName());
        }
        if (path.startsWith("/api/v1/organizations")
                || path.startsWith("/api/v1/facilities")
                || path.startsWith("/api/v1/departments")) {
            return method.getName().startsWith("find")
                    && !AnnotatedElementUtils.hasAnnotation(method, PreAuthorize.class);
        }
        return false;
    }
}
