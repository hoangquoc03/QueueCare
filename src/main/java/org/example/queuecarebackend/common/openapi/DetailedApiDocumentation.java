package org.example.queuecarebackend.common.openapi;

import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.parameters.RequestBody;
import io.swagger.v3.oas.models.responses.ApiResponses;
import org.example.queuecarebackend.common.health.HealthController;
import org.example.queuecarebackend.department.controller.DepartmentController;
import org.example.queuecarebackend.department.controller.DepartmentAdminController;
import org.example.queuecarebackend.department.controller.FacilityDepartmentController;
import org.example.queuecarebackend.doctor.controller.DoctorAdminController;
import org.example.queuecarebackend.doctor.controller.DoctorScheduleController;
import org.example.queuecarebackend.doctor.controller.DoctorSelfController;
import org.example.queuecarebackend.doctor.controller.DoctorServiceController;
import org.example.queuecarebackend.facility.controller.FacilityController;
import org.example.queuecarebackend.facility.controller.FacilityAdminController;
import org.example.queuecarebackend.facilityservice.controller.FacilityServiceController;
import org.example.queuecarebackend.identity.controller.AdminUserController;
import org.example.queuecarebackend.identity.controller.AuthController;
import org.example.queuecarebackend.medicalservice.controller.MedicalServiceController;
import org.example.queuecarebackend.organization.controller.OrganizationController;
import org.example.queuecarebackend.patient.controller.AdminPatientProfileController;
import org.example.queuecarebackend.patient.controller.PatientProfileController;
import org.example.queuecarebackend.specialty.controller.SpecialtyController;
import org.springframework.core.MethodParameter;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.method.HandlerMethod;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class DetailedApiDocumentation {
    private static final Pattern PATH_VARIABLE = Pattern.compile("\\{([^}/]+)}");
    private static final String JSON = "application/json";
    private final Map<String, OperationDoc> documentation = createDocumentation();

    Operation customize(Operation operation, HandlerMethod handlerMethod) {
        OperationDoc doc = documentation.get(key(handlerMethod));
        if (doc == null && isAdditionalController(handlerMethod.getBeanType())) {
            doc = additionalControllerDocumentation(handlerMethod);
        }
        if (doc == null) {
            throw new IllegalStateException("Missing OpenAPI documentation for " + key(handlerMethod));
        }

        operation.setTags(List.of(tag(handlerMethod.getBeanType())));
        operation.setSummary(doc.summary());
        operation.setDescription(doc.description());
        addPathParameters(operation, handlerMethod);
        replaceQueryParameters(operation, doc.queryParameters());
        describeRequestBody(operation, handlerMethod);
        documentResponses(operation, doc);
        if (handlerMethod.getBeanType() == HealthController.class
                && "readiness".equals(handlerMethod.getMethod().getName())) {
            io.swagger.v3.oas.models.responses.ApiResponse success = operation.getResponses().get("200");
            Content content = success.getContent();
            if (content == null) {
                content = new Content();
                success.setContent(content);
            }
            MediaType jsonMediaType = content.get(JSON);
            if (jsonMediaType == null) {
                jsonMediaType = new MediaType();
                content.addMediaType(JSON, jsonMediaType);
            }
            jsonMediaType.setSchema(readinessSuccessSchema());
        }
        return operation;
    }

    int documentedOperationCount() {
        return documentation.size();
    }

    private void addPathParameters(Operation operation, HandlerMethod handlerMethod) {
        RequestMapping classMapping = AnnotatedElementUtils.findMergedAnnotation(
                handlerMethod.getBeanType(), RequestMapping.class
        );
        RequestMapping methodMapping = AnnotatedElementUtils.findMergedAnnotation(
                handlerMethod.getMethod(), RequestMapping.class
        );
        String[] classPaths = classMapping == null || classMapping.path().length == 0
                ? new String[]{""}
                : classMapping.path();
        String[] methodPaths = methodMapping == null || methodMapping.path().length == 0
                ? new String[]{""}
                : methodMapping.path();

        for (String classPath : classPaths) {
            for (String methodPath : methodPaths) {
                Matcher matcher = PATH_VARIABLE.matcher(classPath + methodPath);
                while (matcher.find()) {
                    String name = matcher.group(1);
                    addOrUpdateParameter(operation, new Parameter()
                            .name(name)
                            .in("path")
                            .required(true)
                            .description("UUID của tài nguyên hoặc parent resource.")
                            .schema(new Schema<>().type("string").format("uuid")));
                }
            }
        }
    }

    private void replaceQueryParameters(Operation operation, List<QueryParameterDoc> queryParameterDocs) {
        List<Parameter> parameters = operation.getParameters() == null
                ? new ArrayList<>()
                : new ArrayList<>(operation.getParameters());
        parameters.removeIf(parameter -> "query".equals(parameter.getIn()));
        operation.setParameters(parameters);

        queryParameterDocs.forEach(query -> addOrUpdateParameter(
                operation,
                new Parameter()
                        .name(query.name())
                        .in("query")
                        .required(false)
                        .explode(query.explode())
                        .description(query.description())
                        .schema(query.schema())
        ));
    }

    private void addOrUpdateParameter(Operation operation, Parameter parameter) {
        List<Parameter> parameters = operation.getParameters();
        if (parameters == null) {
            operation.setParameters(new ArrayList<>(List.of(parameter)));
            return;
        }
        for (Parameter existing : parameters) {
            if (parameter.getName().equals(existing.getName())
                    && parameter.getIn().equals(existing.getIn())) {
                existing.setDescription(parameter.getDescription());
                existing.setRequired(parameter.getRequired());
                existing.setSchema(parameter.getSchema());
                return;
            }
        }
        operation.addParametersItem(parameter);
    }

    private void describeRequestBody(Operation operation, HandlerMethod handlerMethod) {
        for (MethodParameter parameter : handlerMethod.getMethodParameters()) {
            if (!parameter.hasParameterAnnotation(org.springframework.web.bind.annotation.RequestBody.class)) {
                continue;
            }
            RequestBody requestBody = operation.getRequestBody();
            if (requestBody != null) {
                requestBody.setRequired(true);
                requestBody.setDescription(
                        "JSON body uses the " + parameter.getParameterType().getSimpleName()
                                + " DTO schema. Required fields and validation constraints follow that DTO."
                );
            }
            return;
        }
    }

    private void documentResponses(Operation operation, OperationDoc doc) {
        ApiResponses responses = operation.getResponses();
        if (responses == null) {
            responses = new ApiResponses();
            operation.setResponses(responses);
        }

        String successCode = Integer.toString(doc.successStatus());
        io.swagger.v3.oas.models.responses.ApiResponse success = responses.remove("200");
        if (success == null) {
            success = responses.get(successCode);
        }
        if (success == null) {
            success = new io.swagger.v3.oas.models.responses.ApiResponse();
        }
        success.setDescription(doc.successDescription());
        if (doc.successStatus() == 204) {
            success.setContent(null);
        }
        responses.addApiResponse(successCode, success);

        for (int status : doc.errorStatuses()) {
            responses.addApiResponse(
                    Integer.toString(status),
                    new io.swagger.v3.oas.models.responses.ApiResponse()
                            .description(errorDescription(status))
                            .content(new Content().addMediaType(
                                    JSON,
                                    new MediaType().schema(errorSchema())
                            ))
            );
        }
    }

    private Schema<Object> errorSchema() {
        Schema<Object> errorItem = new Schema<>();
        errorItem.type("object");
        errorItem.addProperty("field", new Schema<>().type("string"));
        errorItem.addProperty("message", new Schema<>().type("string"));

        Schema<Object> response = new Schema<>();
        response.type("object");
        response.addProperty("success", new Schema<>().type("boolean"));
        response.addProperty("message", new Schema<>().type("string"));
        response.addProperty("data", new Schema<>().type("object").nullable(true));
        response.addProperty("errors", new Schema<>().type("array").items(errorItem));
        response.addProperty("timestamp", new Schema<>().type("string").format("date-time"));
        response.addProperty("path", new Schema<>().type("string"));
        return response;
    }

    private Schema<Object> readinessSuccessSchema() {
        Schema<Object> data = new Schema<>();
        data.type("object");
        data.addProperty("status", new Schema<>().type("string"));
        data.addProperty("database", new Schema<>().type("string"));

        Schema<Object> response = successEnvelopeSchema(data);
        return response;
    }

    private Schema<Object> successEnvelopeSchema(Schema<?> dataSchema) {
        Schema<Object> response = new Schema<>();
        response.type("object");
        response.addProperty("success", new Schema<>().type("boolean"));
        response.addProperty("message", new Schema<>().type("string"));
        response.addProperty("data", dataSchema);
        response.addProperty("timestamp", new Schema<>().type("string").format("date-time"));
        return response;
    }

    private String errorDescription(int status) {
        return switch (status) {
            case 400 -> "Request không hợp lệ hoặc vi phạm validation/query constraints.";
            case 401 -> "Thiếu hoặc không chấp nhận được thông tin xác thực.";
            case 403 -> "Đã xác thực nhưng không đủ role, scope hoặc quyền truy cập.";
            case 404 -> "Không tìm thấy tài nguyên hoặc tài nguyên ngoài phạm vi hiển thị.";
            case 409 -> "Tài nguyên trùng lặp, vi phạm ràng buộc hoặc xung đột nghiệp vụ.";
            case 500 -> "Lỗi hệ thống không được xử lý cụ thể.";
            case 503 -> "Dependency cần thiết chưa sẵn sàng.";
            default -> "Request thất bại.";
        };
    }

    private String tag(Class<?> controller) {
        if (controller == HealthController.class) return "Health";
        if (controller == AuthController.class) return "Authentication";
        if (controller == AdminUserController.class) return "Administrative Users";
        if (controller == OrganizationController.class) return "Organizations";
        if (controller == FacilityController.class) return "Facilities";
        if (controller == DepartmentController.class
                || controller == FacilityDepartmentController.class
                || controller == DepartmentAdminController.class) return "Departments";
        if (controller == FacilityAdminController.class) return "Facilities";
        if (controller == PatientProfileController.class) return "Patient Self-Service";
        if (controller == AdminPatientProfileController.class) return "Administrative Patients";
        if (controller == DoctorAdminController.class || controller == DoctorScheduleController.class
                || controller == DoctorServiceController.class) return "Doctor Administration";
        if (controller == DoctorSelfController.class) return "Doctor Self-Service";
        if (controller == SpecialtyController.class) return "Specialties";
        if (controller == MedicalServiceController.class) return "Medical Services";
        if (controller == FacilityServiceController.class) return "Facility Services";
        return "API";
    }

    private boolean isAdditionalController(Class<?> controller) {
        return Set.of(
                FacilityAdminController.class,
                DepartmentAdminController.class,
                DoctorAdminController.class,
                DoctorScheduleController.class,
                DoctorSelfController.class,
                DoctorServiceController.class,
                SpecialtyController.class,
                MedicalServiceController.class,
                FacilityServiceController.class
        ).contains(controller);
    }

    private OperationDoc additionalControllerDocumentation(HandlerMethod handlerMethod) {
        String method = handlerMethod.getMethod().getName();
        boolean publicRead = (handlerMethod.getBeanType() == SpecialtyController.class && method.equals("publicList"))
                || (handlerMethod.getBeanType() == MedicalServiceController.class && method.equals("listPublic"));
        int successStatus = method.startsWith("create") || method.startsWith("add")
                ? 201
                : method.startsWith("delete") ? 204 : 200;
        List<QueryParameterDoc> queryParameters = List.of();
        if (handlerMethod.getBeanType() == DoctorAdminController.class && method.equals("list")) {
            queryParameters = List.of(
                    textQuery("keyword", "Optional search text in doctor name or code; maximum 150 characters.", 150),
                    uuidQuery("facilityId", "Optional facility filter."),
                    uuidQuery("specialtyId", "Optional specialty filter."),
                    enumQuery("status", "Optional ACTIVE, INACTIVE, or ALL status filter.",
                            List.of("ACTIVE", "INACTIVE", "ALL")),
                    discoveryPage(),
                    discoverySize(),
                    doctorSort()
            );
        } else if ((handlerMethod.getBeanType() == SpecialtyController.class
                && method.equals("adminList"))
                || (handlerMethod.getBeanType() == MedicalServiceController.class
                && method.equals("listAdmin"))) {
            queryParameters = List.of(
                    enumQuery("status", "Optional ACTIVE, INACTIVE, or ALL status filter.",
                            List.of("ACTIVE", "INACTIVE", "ALL")),
                    discoveryPage(),
                    discoverySize(),
                    discoverySort()
            );
        } else if ((handlerMethod.getBeanType() == SpecialtyController.class && method.equals("publicList"))
                || (handlerMethod.getBeanType() == MedicalServiceController.class && method.equals("listPublic"))) {
            queryParameters = List.of(
                    textQuery(
                            "keyword",
                            "Optional trimmed, case-insensitive substring in name or code; blank is ignored, "
                                    + "maximum 150 characters; repeated or overlength values return HTTP 400.",
                            150
                    ),
                    discoveryPage(),
                    discoverySize(),
                    discoverySort()
            );
        } else if (handlerMethod.getBeanType() == FacilityServiceController.class && method.equals("list")) {
            queryParameters = List.of(enumQuery(
                    "status", "Optional ACTIVE, INACTIVE, or ALL status filter.",
                    List.of("ACTIVE", "INACTIVE", "ALL")
            ));
        } else if (handlerMethod.getBeanType() == FacilityAdminController.class
                && Set.of("findAll", "findByOrganization").contains(method)) {
            List<QueryParameterDoc> facilityFilters = new ArrayList<>(discoveryFacilityParameters());
            facilityFilters.add(0, enumQuery("status", "ACTIVE, INACTIVE, or ALL; defaults to ALL.",
                    List.of("ALL", "ACTIVE", "INACTIVE")));
            if (method.equals("findAll")) {
                facilityFilters.add(0, uuidQuery("organizationId", "Optional organization filter."));
            }
            queryParameters = List.copyOf(facilityFilters);
        } else if (handlerMethod.getBeanType() == DepartmentAdminController.class
                && Set.of("findAll", "findByFacility").contains(method)) {
            List<QueryParameterDoc> departmentFilters = new ArrayList<>(discoveryDepartmentParameters());
            departmentFilters.add(0, enumQuery("status", "ACTIVE, INACTIVE, or ALL; defaults to ALL.",
                    List.of("ALL", "ACTIVE", "INACTIVE")));
            if (method.equals("findAll")) {
                departmentFilters.add(0, uuidQuery("facilityId", "Optional facility filter."));
            }
            queryParameters = List.copyOf(departmentFilters);
        }
        String summary = "Management operation: " + method;
        String description = publicRead
                ? "Returns active reference data for doctor and care-service workflows. Unknown query parameters are ignored."
                : "Performs the requested management operation. Administrative reads and writes enforce the "
                        + "caller's AdminScope in the service layer; self-service identity is derived from the "
                        + "authenticated account.";
        return new OperationDoc(
                successStatus,
                summary,
                description,
                successStatus == 204 ? "Operation completed; no response body." : "Operation completed successfully.",
                queryParameters,
                Set.of(400, 401, 403, 404, 409, 500)
        );
    }

    private QueryParameterDoc doctorSort() {
        Schema<String> schema = querySchema("string");
        schema.setDefault("fullName,asc");
        schema.setEnum(List.of("fullName,asc", "fullName,desc"));
        return new QueryParameterDoc("sort",
                "Sort by fullName ascending or descending; default fullName,asc.", schema);
    }

    private QueryParameterDoc uuidQuery(String name, String description) {
        Schema<String> schema = querySchema("string");
        schema.setFormat("uuid");
        return new QueryParameterDoc(name, description, schema);
    }

    private QueryParameterDoc enumQuery(String name, String description, List<String> values) {
        Schema<String> schema = querySchema("string");
        schema.setEnum(values);
        return new QueryParameterDoc(name, description, schema);
    }

    private String key(HandlerMethod handlerMethod) {
        return handlerMethod.getBeanType().getName() + "#" + handlerMethod.getMethod().getName();
    }

    private Map<String, OperationDoc> createDocumentation() {
        Map<String, OperationDoc> docs = new LinkedHashMap<>();

        add(docs, HealthController.class, "health", 200, "Health probe",
                "Returns application liveness without checking database readiness.", "Application is alive.");
        add(docs, HealthController.class, "readiness", 200, "Database readiness probe",
                "Checks whether the configured datasource accepts a connection. Database failure returns HTTP 503.",
                "Application and datasource are ready.", 503);

        add(docs, AuthController.class, "register", 201, "Register an account",
                "Creates a USER account. Email must be valid and at most 254 characters; password must be 10–72 characters; fullName is required and at most 150 characters; phone is optional and at most 30 characters.",
                "Account created.", 400, 409, 500);
        add(docs, AuthController.class, "login", 200, "Log in",
                "Authenticates with email and password. Email is required and valid; password is required. Invalid credentials return 401; pending verification returns 403.",
                "Access and refresh tokens issued.", 400, 401, 403, 500);
        add(docs, AuthController.class, "refresh", 200, "Refresh tokens",
                "Rotates a usable refresh token and issues a new access/refresh token pair. Expired, revoked, unknown, or inactive-account tokens are rejected.",
                "Tokens rotated.", 400, 401, 500);
        add(docs, AuthController.class, "logout", 200, "Log out",
                "Requires the authenticated account and a refreshToken. Revokes the submitted token when found, all refresh tokens for the current account, and its access sessions.",
                "Current account sessions revoked.", 400, 401, 500);
        add(docs, AuthController.class, "me", 200, "Get current account",
                "Returns the authenticated account profile; account identity is taken from the JWT principal.",
                "Current account returned.", 401, 500);
        add(docs, AuthController.class, "changePassword", 200, "Change current password",
                "Requires currentPassword and a newPassword of 10–72 characters. On success, prior refresh tokens and access sessions are revoked.",
                "Password changed.", 400, 401, 404, 500);
        add(docs, AuthController.class, "updateProfile", 200, "Update current profile",
                "Updates fullName and optional phone for the authenticated account only. fullName is required and at most 150 characters; phone is optional and at most 30 characters.",
                "Current profile updated.", 400, 401, 404, 500);

        add(docs, AdminUserController.class, "findAll", 200, "List administrative users",
                "Database-paged account listing. SYSTEM ADMIN sees all accounts; ORGANIZATION ADMIN and FACILITY ADMIN are constrained to their principal scope and cannot see SYSTEM ADMIN accounts.",
                "Page of account responses.", adminUserPageParameters(), 400, 401, 403, 500);
        add(docs, AdminUserController.class, "findById", 200, "Get administrative user",
                "Returns an account only when it is within the caller's authorized scope. Scoped administrators cannot access SYSTEM ADMIN accounts.",
                "Account response.", 400, 401, 403, 404, 500);
        add(docs, AdminUserController.class, "create", 201, "Create administrative user",
                "Creates an account. role defaults to ROLE_USER and status defaults to ACTIVE when omitted. Creating ROLE_ADMIN is restricted to SYSTEM ADMIN and requires a valid admin scope tuple.",
                "Account created.", 400, 401, 403, 409, 500);
        add(docs, AdminUserController.class, "update", 200, "Update administrative user",
                "Updates fullName and optional phone for an in-scope account.",
                "Account updated.", 400, 401, 403, 404, 500);
        add(docs, AdminUserController.class, "updateStatus", 200, "Change administrative user status",
                "Changes status for an in-scope account. Self-status changes and disabling the last active SYSTEM ADMIN are rejected.",
                "Account status updated.", 400, 401, 403, 404, 409, 500);
        add(docs, AdminUserController.class, "updateRoles", 200, "Assign administrative roles",
                "SYSTEM ADMIN only. Updates role set and, when assigning ROLE_ADMIN, the validated admin scope tuple.",
                "Roles and scope updated.", 400, 401, 403, 404, 409, 500);
        add(docs, AdminUserController.class, "resetPassword", 200, "Reset administrative user password",
                "Sets a new password of 10–72 characters for an in-scope account and revokes its sessions.",
                "Password reset.", 400, 401, 403, 404, 500);

        add(docs, OrganizationController.class, "create", 201, "Create organization",
                "SYSTEM ADMIN only. name is required and at most 150 characters; email is optional, valid and at most 254 characters; phone follows the source phone pattern.",
                "Organization created.", 400, 401, 403, 409, 500);
        add(docs, OrganizationController.class, "findAll", 200, "Discover organizations",
                "Returns active organizations. Optional keyword is trimmed, case-insensitive, accent-sensitive and "
                        + "limited to 150 characters; blank values are ignored and repeated scalar values return "
                        + "HTTP 400. Pagination uses page 0, size 20 by default; size is 1–100; sort is name "
                        + "ascending or descending. Unknown query parameters are ignored.",
                "Page of active organizations.", discoveryOrganizationParameters(), 400, 500);
        add(docs, OrganizationController.class, "findById", 200, "Get organization",
                "Returns an active organization. Inactive and missing organizations are not found.",
                "Organization response.", 400, 404, 500);
        add(docs, OrganizationController.class, "update", 200, "Update organization",
                "Updates organization fields for SYSTEM ADMIN or an administrator authorized for that organization.",
                "Organization updated.", 400, 401, 403, 404, 409, 500);
        add(docs, OrganizationController.class, "updateStatus", 200, "Change organization status",
                "Changes ACTIVE/INACTIVE status for an organization within the administrator's scope.",
                "Organization status updated.", 400, 401, 403, 404, 500);
        add(docs, OrganizationController.class, "deactivate", 204, "Deactivate organization",
                "Soft-deactivates the organization by setting its status to INACTIVE. No response body is returned.",
                "Organization deactivated.", 401, 403, 404, 500);

        add(docs, FacilityController.class, "create", 201, "Create facility",
                "Creates a facility under an existing organization within the administrator's scope. organizationId, name and address are required; optional email and phone follow DTO constraints.",
                "Facility created.", 400, 401, 403, 404, 409, 500);
        add(docs, FacilityController.class, "findAll", 200, "Discover facilities",
                "Returns active facilities whose organization is active. Optional keyword and address filters are "
                        + "trimmed, case-insensitive, accent-sensitive; blank values are ignored and maximum lengths "
                        + "are 150 and 500. Discovery pagination and sorting apply. Repeated scalar values return "
                        + "HTTP 400; unknown query parameters are ignored.",
                "Page of active facilities.", discoveryFacilityParameters(), 400, 500);
        add(docs, FacilityController.class, "findById", 200, "Get facility",
                "Returns an active facility under an active organization. Missing or inactive hierarchy returns 404.",
                "Facility response.", 400, 404, 500);
        add(docs, FacilityController.class, "findByOrganization", 200, "List facilities in organization",
                "Returns matching active facilities for an active organization. Optional keyword and address filters "
                        + "are trimmed, case-insensitive and limited to 150 and 500 characters; blank values are "
                        + "ignored. Discovery pagination and sorting apply; repeated scalar values return HTTP 400 "
                        + "and unknown query parameters are ignored. An active parent with no matches returns an "
                        + "empty page.",
                "Page of facilities.", discoveryFacilityParameters(), 400, 404, 500);
        add(docs, FacilityController.class, "update", 200, "Update facility",
                "Updates facility fields and parent organization. Authorization checks both current and requested organization scope.",
                "Facility updated.", 400, 401, 403, 404, 409, 500);
        add(docs, FacilityController.class, "updateStatus", 200, "Change facility status",
                "Changes ACTIVE/INACTIVE status within the facility's authorized scope.",
                "Facility status updated.", 400, 401, 403, 404, 500);
        add(docs, FacilityController.class, "deactivate", 204, "Deactivate facility",
                "Soft-deactivates the facility by setting its status to INACTIVE. No response body is returned.",
                "Facility deactivated.", 401, 403, 404, 500);

        add(docs, DepartmentController.class, "create", 201, "Create department",
                "Creates a department under an existing facility in the administrator's scope. facilityId and name are required; description is optional.",
                "Department created.", 400, 401, 403, 404, 409, 500);
        add(docs, DepartmentController.class, "findAll", 200, "Discover departments",
                "Returns active departments whose facility and organization ancestors are active. Optional keyword "
                        + "is trimmed and limited to 150 characters; blank values are ignored. Discovery pagination "
                        + "and sorting apply. Repeated scalar values return HTTP 400; unknown query parameters are "
                        + "ignored.",
                "Page of active departments.", discoveryDepartmentParameters(), 400, 500);
        add(docs, DepartmentController.class, "findById", 200, "Get department",
                "Returns an active department under an active facility and organization. Missing or inactive hierarchy returns 404.",
                "Department response.", 400, 404, 500);
        add(docs, DepartmentController.class, "update", 200, "Update department",
                "Updates department fields and facility relationship after checking authorization for both current and requested facility.",
                "Department updated.", 400, 401, 403, 404, 409, 500);
        add(docs, DepartmentController.class, "updateStatus", 200, "Change department status",
                "Changes ACTIVE/INACTIVE status within the department facility's authorized scope.",
                "Department status updated.", 400, 401, 403, 404, 500);
        add(docs, DepartmentController.class, "deactivate", 204, "Deactivate department",
                "Soft-deactivates the department by setting its status to INACTIVE. No response body is returned.",
                "Department deactivated.", 401, 403, 404, 500);
        add(docs, FacilityDepartmentController.class, "findByFacility", 200, "List departments in facility",
                "Returns active departments for an active facility under an active organization. Optional keyword "
                        + "is trimmed and limited to 150 characters; blank values are ignored. Discovery pagination "
                        + "applies. Repeated scalar values return HTTP 400; unknown query parameters are ignored.",
                "Page of departments.", discoveryDepartmentParameters(), 400, 404, 500);

        add(docs, PatientProfileController.class, "create", 201, "Create own patient profile",
                "Creates a profile owned by the authenticated account; accountId is derived from the principal. fullName and dateOfBirth are required; dateOfBirth cannot be in the future.",
                "Patient profile created.", 400, 401, 403, 500);
        add(docs, PatientProfileController.class, "findAll", 200, "List own patient profiles",
                "Returns only profiles owned by the authenticated account. Spring Pageable defaults to page 0, size 20, "
                        + "and createdAt ascending; negative or malformed page values resolve to 0, invalid/non-positive "
                        + "sizes resolve to 20, and sizes above 100 are clamped to 100. The repository query applies "
                        + "createdAt descending as its primary ordering; no application-specific sort allowlist is "
                        + "declared.",
                "Page of owned profiles.", patientPageParameters(true), 400, 401, 403, 500);
        add(docs, PatientProfileController.class, "findById", 200, "Get own patient profile",
                "Returns a profile only when it belongs to the authenticated account.",
                "Owned patient profile.", 400, 401, 403, 404, 500);
        add(docs, PatientProfileController.class, "update", 200, "Update own patient profile",
                "Updates only a profile owned by the authenticated account. Update fields are optional; supplied values are validated.",
                "Owned patient profile updated.", 400, 401, 403, 404, 500);

        add(docs, AdminPatientProfileController.class, "findAll", 200, "List patient profiles",
                "SYSTEM ADMIN only. Spring Pageable defaults to page 0, size 20, and createdAt ascending; negative or "
                        + "malformed page values resolve to 0, invalid/non-positive sizes resolve to 20, and sizes "
                        + "above 100 are clamped to 100. Sort expressions have no application-specific allowlist.",
                "Page of patient profiles.", patientPageParameters(false), 400, 401, 403, 500);
        add(docs, AdminPatientProfileController.class, "findById", 200, "Get patient profile",
                "SYSTEM ADMIN only.",
                "Patient profile.", 400, 401, 403, 404, 500);
        add(docs, AdminPatientProfileController.class, "create", 201, "Create patient profile",
                "SYSTEM ADMIN only. accountId, fullName and dateOfBirth are required; dateOfBirth cannot be in the future.",
                "Patient profile created.", 400, 401, 403, 404, 500);
        add(docs, AdminPatientProfileController.class, "update", 200, "Update patient profile",
                "SYSTEM ADMIN only. Update fields are optional; supplied values are validated.",
                "Patient profile updated.", 400, 401, 403, 404, 500);
        add(docs, AdminPatientProfileController.class, "changeStatus", 200, "Change patient profile status",
                "SYSTEM ADMIN only. Sets the requested ACTIVE/INACTIVE profile status.",
                "Patient profile status updated.", 400, 401, 403, 404, 500);

        if (docs.size() != 45) {
            throw new IllegalStateException("Expected 45 documented API operations, found " + docs.size());
        }
        return Map.copyOf(docs);
    }

    private void add(
            Map<String, OperationDoc> docs,
            Class<?> controller,
            String method,
            int successStatus,
            String summary,
            String description,
            List<QueryParameterDoc> queryParameters,
            int... errorStatuses
    ) {
        add(docs, controller, method, successStatus, summary, description,
                successStatus == 204 ? "No content." : "Operation completed successfully.",
                queryParameters, errorStatuses);
    }

    private void add(
            Map<String, OperationDoc> docs,
            Class<?> controller,
            String method,
            int successStatus,
            String summary,
            String description,
            String successDescription,
            int... errorStatuses
    ) {
        add(docs, controller, method, successStatus, summary, description, successDescription,
                List.of(), errorStatuses);
    }

    private void add(
            Map<String, OperationDoc> docs,
            Class<?> controller,
            String method,
            int successStatus,
            String summary,
            String description,
            String successDescription,
            List<QueryParameterDoc> queryParameters,
            int... errorStatuses
    ) {
        String key = controller.getName() + "#" + method;
        OperationDoc previous = docs.put(key, new OperationDoc(
                successStatus,
                summary,
                description,
                successDescription,
                queryParameters,
                Arrays.stream(errorStatuses).boxed().collect(java.util.stream.Collectors.toUnmodifiableSet())
        ));
        if (previous != null) {
            throw new IllegalStateException("Duplicate OpenAPI documentation entry for " + key);
        }
    }

    private List<QueryParameterDoc> discoveryOrganizationParameters() {
        return List.of(
                textQuery("keyword",
                        "Optional trimmed, case-insensitive keyword; blank is ignored, maximum 150 characters, "
                                + "and repeated values return HTTP 400.",
                        150),
                discoveryPage(),
                discoverySize(),
                discoverySort()
        );
    }

    private List<QueryParameterDoc> discoveryFacilityParameters() {
        return List.of(
                textQuery("keyword",
                        "Optional trimmed, case-insensitive keyword; blank is ignored, maximum 150 characters, "
                                + "and repeated values return HTTP 400.",
                        150),
                textQuery("address",
                        "Optional trimmed, case-insensitive address filter; blank is ignored, maximum 500 characters, "
                                + "and repeated values return HTTP 400.",
                        500),
                discoveryPage(),
                discoverySize(),
                discoverySort()
        );
    }

    private List<QueryParameterDoc> discoveryDepartmentParameters() {
        return List.of(
                textQuery("keyword",
                        "Optional trimmed, case-insensitive keyword; blank is ignored, maximum 150 characters, "
                                + "and repeated values return HTTP 400.",
                        150),
                discoveryPage(),
                discoverySize(),
                discoverySort()
        );
    }

    private List<QueryParameterDoc> adminUserPageParameters() {
        return List.of(
                integerQuery("page", "Zero-based page index; default 0.", 0, 0, null),
                integerQuery("size", "Page size; default 20; accepted range 1–100.", 20, 1, 100),
                repeatedTextQuery("sort", "Repeatable property,direction values. Defaults to createdAt,asc. Allowed properties: id, email, fullName, phone, status, adminScope, organizationId, facilityId, createdAt, updatedAt; direction asc or desc. ID is appended as stable tie-breaker.")
        );
    }

    private List<QueryParameterDoc> patientPageParameters(boolean ownerList) {
        Schema<String> sortItemSchema = querySchema("string");
        Schema<List<String>> sortSchema = querySchema("array").items(sortItemSchema);
        sortSchema.setDefault(List.of("createdAt,asc"));
        return List.of(
                integerQuery("page",
                        "Zero-based page index; default 0. Negative or malformed values resolve to 0; repeated "
                                + "values use the first value.",
                        0, null, null),
                integerQuery("size",
                        "Page size; default 20. Non-positive or malformed values resolve to 20; "
                                + "values above 100 are clamped to 100; repeated values use the first value.",
                        20, null, null),
                new QueryParameterDoc(
                        "sort",
                        ownerList
                                ? "Repeatable Spring Pageable property,direction expressions; default is createdAt,asc. The repository applies createdAt descending as the primary ordering. No application-specific sort allowlist is declared."
                                : "Repeatable Spring Pageable property,direction expressions; default is createdAt,asc. No application-specific sort allowlist is declared.",
                        sortSchema,
                        true
                )
        );
    }

    private QueryParameterDoc discoveryPage() {
        return integerQuery("page",
                "Zero-based page index; default 0; minimum 0. Invalid values and repeated values return HTTP 400.",
                0, 0, null);
    }

    private QueryParameterDoc discoverySize() {
        return integerQuery("size",
                "Page size; default 20; accepted range 1–100. Invalid and repeated values return HTTP 400.",
                20, 1, 100);
    }

    private QueryParameterDoc discoverySort() {
        Schema<String> schema = querySchema("string");
        schema.setDefault("name,asc");
        schema.setEnum(List.of("name,asc", "name,desc"));
        return new QueryParameterDoc(
                "sort",
                "Single value only: name,asc or name,desc; default name,asc. Duplicate sort parameters return HTTP 400.",
                schema
        );
    }

    private QueryParameterDoc textQuery(String name, String description) {
        return new QueryParameterDoc(name, description, querySchema("string"));
    }

    private QueryParameterDoc textQuery(String name, String description, int maximumLength) {
        Schema<String> schema = querySchema("string");
        schema.setMaxLength(maximumLength);
        return new QueryParameterDoc(name, description, schema);
    }

    private QueryParameterDoc repeatedTextQuery(String name, String description) {
        Schema<String> items = querySchema("string");
        Schema<List<String>> schema = querySchema("array").items(items);
        return new QueryParameterDoc(name, description, schema, true);
    }

    private QueryParameterDoc integerQuery(
            String name,
            String description,
            int defaultValue,
            Integer minimum,
            Integer maximum
    ) {
        Schema<Integer> schema = querySchema("integer").format("int32");
        schema.setDefault(defaultValue);
        if (minimum != null) schema.setMinimum(java.math.BigDecimal.valueOf(minimum));
        if (maximum != null) schema.setMaximum(java.math.BigDecimal.valueOf(maximum));
        return new QueryParameterDoc(name, description, schema);
    }

    private <T> Schema<T> querySchema(String type) {
        Schema<T> schema = new Schema<>();
        schema.addType(type);
        return schema;
    }

    private record OperationDoc(
            int successStatus,
            String summary,
            String description,
            String successDescription,
            List<QueryParameterDoc> queryParameters,
            Set<Integer> errorStatuses
    ) {
    }

    private record QueryParameterDoc(String name, String description, Schema<?> schema, boolean explode) {
        private QueryParameterDoc(String name, String description, Schema<?> schema) {
            this(name, description, schema, false);
        }
    }
}
