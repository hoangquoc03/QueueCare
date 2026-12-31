package org.example.queuecarebackend.common.openapi;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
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
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.method.HandlerMethod;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

@Configuration
public class OpenApiConfiguration {
    public static final String BEARER_AUTH_SCHEME = "bearerAuth";

    @Bean
    public OpenAPI queueCareOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("QUEUECARE Hospital Backend API")
                        .description("REST API cho xác thực, quản trị, dữ liệu cơ sở y tế và hồ sơ bệnh nhân.")
                        .version("v1"))
                .components(new Components().addSecuritySchemes(
                        BEARER_AUTH_SCHEME,
                        new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                ));
    }

    @Bean
    public OperationCustomizer queueCareOperationCustomizer() {
        DetailedApiDocumentation apiDocumentation = new DetailedApiDocumentation();
        return (operation, handlerMethod) -> {
            apiDocumentation.customize(operation, handlerMethod);
            if (isPublic(handlerMethod)) {
                operation.setSecurity(List.of());
                return operation;
            }

            operation.setSecurity(List.of(new SecurityRequirement().addList(BEARER_AUTH_SCHEME)));
            operation.setDescription(appendSecurityDescription(
                    operation.getDescription(),
                    securityDescription(handlerMethod)
            ));
            return operation;
        };
    }

    private boolean isPublic(HandlerMethod handlerMethod) {
        Class<?> controller = handlerMethod.getBeanType();
        String methodName = handlerMethod.getMethod().getName();

        if (controller == AuthController.class) {
            return Set.of("register", "login", "refresh").contains(methodName);
        }
        if (controller == HealthController.class
                || controller == OrganizationController.class
                || controller == FacilityController.class
                || controller == DepartmentController.class
                || controller == FacilityDepartmentController.class) {
            return isPublicGet(handlerMethod)
                    && !AnnotatedElementUtils.hasAnnotation(handlerMethod.getMethod(), PreAuthorize.class)
                    && !AnnotatedElementUtils.hasAnnotation(controller, PreAuthorize.class);
        }
        if (controller == SpecialtyController.class || controller == MedicalServiceController.class) {
            return Set.of("publicList", "listPublic").contains(methodName)
                    && isPublicGet(handlerMethod);
        }
        return false;
    }

    private boolean isPublicGet(HandlerMethod handlerMethod) {
        RequestMapping mapping = AnnotatedElementUtils.findMergedAnnotation(
                handlerMethod.getMethod(), RequestMapping.class
        );
        return mapping != null && Arrays.asList(mapping.method()).contains(RequestMethod.GET);
    }

    private String securityDescription(HandlerMethod handlerMethod) {
        Class<?> controller = handlerMethod.getBeanType();
        if (controller == AdminUserController.class) {
            return "Yêu cầu ROLE_ADMIN. Service giới hạn dữ liệu theo scope SYSTEM, ORGANIZATION hoặc FACILITY của principal.";
        }
        if (controller == AdminPatientProfileController.class) {
            return "Yêu cầu ROLE_ADMIN và SYSTEM admin scope.";
        }
        if (controller == PatientProfileController.class) {
            return "Yêu cầu ROLE_USER; chỉ truy cập hồ sơ thuộc account hiện tại.";
        }
        if (controller == DoctorSelfController.class) {
            return "Yêu cầu ROLE_DOCTOR; hồ sơ và dữ liệu được xác định từ account hiện tại.";
        }
        if (controller == DoctorAdminController.class
                || controller == DoctorScheduleController.class
                || controller == DoctorServiceController.class
                || controller == FacilityServiceController.class) {
            return "Yêu cầu ROLE_ADMIN; service áp dụng kiểm tra AdminScope trên bác sĩ và Facility đích.";
        }
        if (controller == FacilityAdminController.class || controller == DepartmentAdminController.class) {
            return "Yêu cầu ROLE_ADMIN; service giới hạn kết quả và truy cập theo AdminScope của principal.";
        }
        if (controller == OrganizationController.class
                && "create".equals(handlerMethod.getMethod().getName())) {
            return "Yêu cầu ROLE_ADMIN và SYSTEM admin scope.";
        }
        if (controller == OrganizationController.class
                && Set.of("findAll", "findById").contains(handlerMethod.getMethod().getName())) {
            return "Yêu cầu ROLE_ADMIN; SYSTEM truy cập mọi tổ chức, ORGANIZATION chỉ truy cập tổ chức được gán, "
                    + "FACILITY chỉ truy cập tổ chức cha đã xác minh từ Facility được gán.";
        }
        if (controller == OrganizationController.class
                || controller == FacilityController.class
                || controller == DepartmentController.class) {
            return "Yêu cầu ROLE_ADMIN; service áp dụng kiểm tra organization/facility scope.";
        }
        return "Yêu cầu JWT hợp lệ.";
    }

    private String appendSecurityDescription(String existing, String securityDescription) {
        String securityNote = "**Authorization:** " + securityDescription;
        return existing == null || existing.isBlank()
                ? securityNote
                : existing + "\n\n" + securityNote;
    }
}
