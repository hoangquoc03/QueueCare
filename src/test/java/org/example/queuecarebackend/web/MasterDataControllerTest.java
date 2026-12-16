package org.example.queuecarebackend.web;

import org.example.queuecarebackend.common.exception.GlobalExceptionHandler;
import org.example.queuecarebackend.common.exception.ResourceNotFoundException;
import org.example.queuecarebackend.common.persistence.RecordStatus;
import org.example.queuecarebackend.department.controller.DepartmentController;
import org.example.queuecarebackend.department.dto.DepartmentRequest;
import org.example.queuecarebackend.department.service.DepartmentService;
import org.example.queuecarebackend.facility.controller.FacilityController;
import org.example.queuecarebackend.facility.dto.FacilityRequest;
import org.example.queuecarebackend.facility.service.FacilityService;
import org.example.queuecarebackend.organization.controller.OrganizationController;
import org.example.queuecarebackend.organization.dto.OrganizationRequest;
import org.example.queuecarebackend.organization.dto.OrganizationResponse;
import org.example.queuecarebackend.organization.service.OrganizationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class MasterDataControllerTest {
    private final LocalValidatorFactoryBean validator = createValidator();

    @AfterEach
    void closeValidator() {
        validator.close();
    }

    @Test
    void organizationCreateReturnsCreatedResponseAndValidatesInput() throws Exception {
        OrganizationService service = mock(OrganizationService.class);
        UUID id = UUID.randomUUID();
        when(service.create(any(OrganizationRequest.class))).thenReturn(new OrganizationResponse(
                id,
                "QUEUECARE",
                null,
                null,
                RecordStatus.ACTIVE,
                Instant.now(),
                Instant.now()
        ));
        MockMvc mvc = mvc(new OrganizationController(service));

        mvc.perform(post("/api/v1/organizations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"QUEUECARE\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(id.toString()));

        mvc.perform(post("/api/v1/organizations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errors[0].message").value("Tên tổ chức không được để trống"));
    }

    @Test
    void facilityCreateReturnsVietnameseNotFoundForMissingOrganization() throws Exception {
        FacilityService service = mock(FacilityService.class);
        UUID organizationId = UUID.randomUUID();
        doThrow(new ResourceNotFoundException("Không tìm thấy tổ chức"))
                .when(service).create(any(FacilityRequest.class));
        MockMvc mvc = mvc(new FacilityController(service));

        mvc.perform(post("/api/v1/facilities")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":\"" + organizationId
                                + "\",\"name\":\"Cơ sở A\",\"address\":\"Địa chỉ\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Không tìm thấy tổ chức"));
    }

    @Test
    void departmentCreateReturnsVietnameseNotFoundForMissingFacility() throws Exception {
        DepartmentService service = mock(DepartmentService.class);
        UUID facilityId = UUID.randomUUID();
        doThrow(new ResourceNotFoundException("Không tìm thấy cơ sở y tế"))
                .when(service).create(any(DepartmentRequest.class));
        MockMvc mvc = mvc(new DepartmentController(service));

        mvc.perform(post("/api/v1/departments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"facilityId\":\"" + facilityId + "\",\"name\":\"Khoa Nội\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Không tìm thấy cơ sở y tế"));
    }

    private MockMvc mvc(Object controller) {
        return MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .build();
    }

    private LocalValidatorFactoryBean createValidator() {
        LocalValidatorFactoryBean bean = new LocalValidatorFactoryBean();
        bean.afterPropertiesSet();
        return bean;
    }
}
