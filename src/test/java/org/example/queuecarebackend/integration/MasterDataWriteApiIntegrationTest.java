package org.example.queuecarebackend.integration;

import jakarta.persistence.EntityManager;
import org.example.queuecarebackend.common.persistence.RecordStatus;
import org.example.queuecarebackend.department.entity.Department;
import org.example.queuecarebackend.department.repository.DepartmentRepository;
import org.example.queuecarebackend.facility.entity.Facility;
import org.example.queuecarebackend.facility.repository.FacilityRepository;
import org.example.queuecarebackend.identity.entity.Account;
import org.example.queuecarebackend.identity.entity.AccountRole;
import org.example.queuecarebackend.identity.entity.AccountStatus;
import org.example.queuecarebackend.identity.entity.AdminScope;
import org.example.queuecarebackend.identity.repository.AccountRepository;
import org.example.queuecarebackend.identity.repository.AuditRecordRepository;
import org.example.queuecarebackend.identity.security.JwtService;
import org.example.queuecarebackend.organization.entity.Organization;
import org.example.queuecarebackend.organization.repository.OrganizationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.hamcrest.Matchers.hasItems;

@org.springframework.test.context.ContextConfiguration(initializers = org.example.queuecarebackend.testsupport.H2DatasourceIsolationGuard.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK, properties = {
        "spring.datasource.url=jdbc:h2:mem:master-data-write-api;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "queuecare.jwt.secret=test-only-master-data-write-api-secret"
})
@AutoConfigureMockMvc
@Transactional
class MasterDataWriteApiIntegrationTest {
    private static final String TEST_HASH = "test-only-hash";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private FacilityRepository facilityRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private AuditRecordRepository auditRecordRepository;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private EntityManager entityManager;

    private Organization organizationA;
    private Organization organizationB;
    private Facility facilityA;
    private Facility facilityB;
    private Department departmentA;
    private Department departmentB;
    private Account systemAdmin;
    private Account organizationAdmin;
    private Account facilityAdmin;
    private Account user;

    @BeforeEach
    void createSyntheticHierarchyAndActors() {
        organizationA = organizationRepository.saveAndFlush(
                new Organization("Write Test Organization A", "write-a@example.test", "0900000101")
        );
        organizationB = organizationRepository.saveAndFlush(
                new Organization("Write Test Organization B", "write-b@example.test", "0900000102")
        );
        facilityA = facilityRepository.saveAndFlush(
                new Facility(organizationA, "Write Test Facility A", "Address A", null, null)
        );
        facilityB = facilityRepository.saveAndFlush(
                new Facility(organizationB, "Write Test Facility B", "Address B", null, null)
        );
        departmentA = departmentRepository.saveAndFlush(
                new Department(facilityA, "Write Test Department A", "Initial description")
        );
        departmentB = departmentRepository.saveAndFlush(
                new Department(facilityB, "Write Test Department B", "Initial description")
        );

        systemAdmin = saveAdmin("system-admin", AdminScope.SYSTEM, null, null);
        organizationAdmin = saveAdmin(
                "organization-admin", AdminScope.ORGANIZATION, organizationA.getId(), null
        );
        facilityAdmin = saveAdmin(
                "facility-admin", AdminScope.FACILITY, organizationA.getId(), facilityA.getId()
        );
        user = saveUser("ordinary-user");
    }

    @Test
    void systemAdminCanCreateUpdateChangeStatusAndDeactivateOrganization() throws Exception {
        String createResponse = responseBody(post("/api/v1/organizations")
                .header("Authorization", bearer(systemAdmin))
                .contentType(MediaType.APPLICATION_JSON)
                .content(organizationBody("Created Organization", "created-org@example.test", null)), 201);
        UUID createdId = UUID.fromString(com.jayway.jsonpath.JsonPath.read(createResponse, "$.data.id"));

        mockMvc.perform(put("/api/v1/organizations/{id}", createdId)
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(organizationBody("Updated Organization", "updated-org@example.test", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.name").value("Updated Organization"));
        mockMvc.perform(patch("/api/v1/organizations/{id}/status", createdId)
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"INACTIVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("INACTIVE"));
        mockMvc.perform(patch("/api/v1/organizations/{id}/status", createdId)
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACTIVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));
        mockMvc.perform(delete("/api/v1/organizations/{id}", createdId)
                        .header("Authorization", bearer(systemAdmin)))
                .andExpect(status().isNoContent());

        entityManager.flush();
        entityManager.clear();
        Organization persisted = organizationRepository.findById(createdId).orElseThrow();
        assertThat(persisted.getName()).isEqualTo("Updated Organization");
        assertThat(persisted.getStatus()).isEqualTo(RecordStatus.INACTIVE);
    }

    @Test
    void systemAdminCanCreateUpdateChangeStatusAndDeactivateFacility() throws Exception {
        String createResponse = responseBody(post("/api/v1/facilities")
                .header("Authorization", bearer(systemAdmin))
                .contentType(MediaType.APPLICATION_JSON)
                .content(facilityBody(organizationA.getId(), "Created Facility", "Address C")), 201);
        UUID createdId = UUID.fromString(com.jayway.jsonpath.JsonPath.read(createResponse, "$.data.id"));

        mockMvc.perform(put("/api/v1/facilities/{id}", createdId)
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(facilityBody(organizationB.getId(), "Moved Facility", "Address D")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.organizationId").value(organizationB.getId().toString()))
                .andExpect(jsonPath("$.data.name").value("Moved Facility"));
        mockMvc.perform(patch("/api/v1/facilities/{id}/status", createdId)
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"INACTIVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("INACTIVE"));
        mockMvc.perform(delete("/api/v1/facilities/{id}", createdId)
                        .header("Authorization", bearer(systemAdmin)))
                .andExpect(status().isNoContent());

        entityManager.flush();
        entityManager.clear();
        Facility persisted = facilityRepository.findById(createdId).orElseThrow();
        assertThat(persisted.getOrganization().getId()).isEqualTo(organizationB.getId());
        assertThat(persisted.getStatus()).isEqualTo(RecordStatus.INACTIVE);
    }

    @Test
    void adminFacilityReadsFilterAllStatusesAndIncludeInactiveOrganizations() throws Exception {
        Organization inactiveOrganization = new Organization(
                "Inactive History Organization", null, null
        );
        inactiveOrganization.changeStatus(RecordStatus.INACTIVE);
        inactiveOrganization = organizationRepository.saveAndFlush(inactiveOrganization);

        Facility inactiveFacility = new Facility(
                organizationA, "Historical Inactive Clinic", "Old Road", null, null
        );
        inactiveFacility.changeStatus(RecordStatus.INACTIVE);
        inactiveFacility = facilityRepository.saveAndFlush(inactiveFacility);
        Facility facilityUnderInactiveOrganization = facilityRepository.saveAndFlush(
                new Facility(inactiveOrganization, "Historical Active Clinic", "History Road", null, null)
        );

        mockMvc.perform(get("/api/v1/admin/facilities")
                        .header("Authorization", bearer(systemAdmin))
                        .param("status", "ALL")
                        .param("page", "0")
                        .param("size", "2")
                        .param("sort", "name,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(4))
                .andExpect(jsonPath("$.data.totalPages").value(2))
                .andExpect(jsonPath("$.data.content.length()").value(2));

        mockMvc.perform(get("/api/v1/admin/facilities")
                        .header("Authorization", bearer(systemAdmin))
                        .param("status", "ACTIVE")
                        .param("page", "0")
                        .param("size", "10")
                        .param("sort", "name,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(3))
                .andExpect(jsonPath("$.data.content[*].status").value(
                        org.hamcrest.Matchers.everyItem(org.hamcrest.Matchers.is("ACTIVE"))
                ));

        mockMvc.perform(get("/api/v1/admin/facilities")
                        .header("Authorization", bearer(systemAdmin))
                        .param("status", "INACTIVE")
                        .param("keyword", "Historical Inactive")
                        .param("address", "Old Road")
                        .param("organizationId", organizationA.getId().toString())
                        .param("page", "0")
                        .param("size", "10")
                        .param("sort", "name,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].id").value(inactiveFacility.getId().toString()))
                .andExpect(jsonPath("$.data.content[0].status").value("INACTIVE"));

        mockMvc.perform(get("/api/v1/admin/organizations/{organizationId}/facilities",
                        inactiveOrganization.getId())
                        .header("Authorization", bearer(systemAdmin))
                        .param("status", "ALL")
                        .param("keyword", "Historical Active")
                        .param("address", "History Road")
                        .param("page", "0")
                        .param("size", "10")
                        .param("sort", "name,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].id")
                        .value(facilityUnderInactiveOrganization.getId().toString()));

        mockMvc.perform(get("/api/v1/admin/facilities/{id}", inactiveFacility.getId())
                        .header("Authorization", bearer(systemAdmin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("INACTIVE"));

        mockMvc.perform(get("/api/v1/facilities")
                        .param("page", "0")
                        .param("size", "20")
                        .param("sort", "name,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.content[*].id")
                        .value(org.hamcrest.Matchers.not(hasItems(
                                inactiveFacility.getId().toString(),
                                facilityUnderInactiveOrganization.getId().toString()
                        ))));
    }

    @Test
    void adminFacilityReadEndpointsEnforceRoleAndAdminScope() throws Exception {
        mockMvc.perform(get("/api/v1/admin/facilities")
                        .header("Authorization", bearer(user))
                        .param("status", "ALL"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/admin/facilities")
                        .header("Authorization", bearer(organizationAdmin))
                        .param("status", "ALL")
                        .param("page", "0")
                        .param("size", "10")
                        .param("sort", "name,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].id").value(facilityA.getId().toString()));

        mockMvc.perform(get("/api/v1/admin/facilities")
                        .header("Authorization", bearer(organizationAdmin))
                        .param("organizationId", organizationB.getId().toString())
                        .param("status", "ALL"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/admin/facilities")
                        .header("Authorization", bearer(facilityAdmin))
                        .param("status", "ALL")
                        .param("page", "0")
                        .param("size", "10")
                        .param("sort", "name,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].id").value(facilityA.getId().toString()));

        mockMvc.perform(get("/api/v1/admin/facilities/{id}", facilityB.getId())
                        .header("Authorization", bearer(organizationAdmin)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/facilities/{id}", facilityA.getId())
                        .header("Authorization", bearer(facilityAdmin)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/admin/facilities/{id}", facilityB.getId())
                        .header("Authorization", bearer(facilityAdmin)))
                .andExpect(status().isForbidden());
    }

    @Test
    void facilityReactivationAndDeactivationKeepInactiveOrganizationUnchangedAndAreAudited()
            throws Exception {
        organizationA.changeStatus(RecordStatus.INACTIVE);
        Facility facility = new Facility(
                organizationA, "Status Transition Clinic", "Status Road", null, null
        );
        facility.changeStatus(RecordStatus.INACTIVE);
        facility = facilityRepository.saveAndFlush(facility);
        UUID facilityId = facility.getId();

        mockMvc.perform(patch("/api/v1/facilities/{id}/status", facilityId)
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACTIVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));

        entityManager.flush();
        entityManager.clear();
        assertThat(organizationRepository.findById(organizationA.getId()).orElseThrow().getStatus())
                .isEqualTo(RecordStatus.INACTIVE);
        assertThat(auditRecordRepository.countByActionAndResultAndResourceId(
                "FACILITY_STATUS_CHANGE", "SUCCESS", facilityId.toString()
        )).isEqualTo(1);

        mockMvc.perform(patch("/api/v1/facilities/{id}/status", facilityId)
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"INACTIVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("INACTIVE"));
        assertThat(auditRecordRepository.countByActionAndResultAndResourceId(
                "FACILITY_STATUS_CHANGE", "SUCCESS", facilityId.toString()
        )).isEqualTo(2);
    }

    @Test
    void adminDepartmentReadsIncludeInactiveStatusesAndInactiveAncestors() throws Exception {
        organizationB.changeStatus(RecordStatus.INACTIVE);
        organizationRepository.saveAndFlush(organizationB);
        facilityB.changeStatus(RecordStatus.INACTIVE);
        facilityRepository.saveAndFlush(facilityB);

        Department inactiveDepartment = new Department(
                facilityA,
                "History Department",
                "Archived"
        );
        inactiveDepartment.changeStatus(RecordStatus.INACTIVE);
        inactiveDepartment = departmentRepository.saveAndFlush(inactiveDepartment);
        Department inactiveParentDepartment = new Department(
                facilityB,
                "Archived Parent Department",
                null
        );
        inactiveParentDepartment.changeStatus(RecordStatus.INACTIVE);
        inactiveParentDepartment = departmentRepository.saveAndFlush(inactiveParentDepartment);

        mockMvc.perform(get("/api/v1/admin/departments")
                        .header("Authorization", bearer(systemAdmin))
                        .param("status", "ALL")
                        .param("page", "0")
                        .param("size", "1")
                        .param("sort", "name,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(4))
                .andExpect(jsonPath("$.data.totalPages").value(4))
                .andExpect(jsonPath("$.data.content.length()").value(1));

        mockMvc.perform(get("/api/v1/admin/departments")
                        .header("Authorization", bearer(systemAdmin))
                        .param("status", "ACTIVE")
                        .param("keyword", "Write Test Department")
                        .param("page", "0")
                        .param("size", "10")
                        .param("sort", "name,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.content[*].status").value(
                        org.hamcrest.Matchers.everyItem(org.hamcrest.Matchers.is("ACTIVE"))
                ));

        mockMvc.perform(get("/api/v1/admin/departments")
                        .header("Authorization", bearer(systemAdmin))
                        .param("status", "INACTIVE")
                        .param("keyword", "History")
                        .param("facilityId", facilityA.getId().toString())
                        .param("page", "0")
                        .param("size", "10")
                        .param("sort", "name,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].id")
                        .value(inactiveDepartment.getId().toString()))
                .andExpect(jsonPath("$.data.content[0].status").value("INACTIVE"));

        mockMvc.perform(get("/api/v1/admin/departments/{id}", inactiveDepartment.getId())
                        .header("Authorization", bearer(systemAdmin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("INACTIVE"));

        mockMvc.perform(get(
                        "/api/v1/admin/departments/{id}",
                        inactiveParentDepartment.getId()
                ).header("Authorization", bearer(systemAdmin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("INACTIVE"));

        mockMvc.perform(get("/api/v1/admin/facilities/{facilityId}/departments", facilityB.getId())
                        .header("Authorization", bearer(systemAdmin))
                        .param("status", "ALL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.content[*].id").value(org.hamcrest.Matchers.hasItems(
                        departmentB.getId().toString(),
                        inactiveParentDepartment.getId().toString()
                )));
        mockMvc.perform(get("/api/v1/admin/facilities/{facilityId}/departments", facilityB.getId())
                        .header("Authorization", bearer(systemAdmin))
                        .param("status", "INACTIVE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].id")
                        .value(inactiveParentDepartment.getId().toString()));

        mockMvc.perform(get("/api/v1/departments")
                        .param("page", "0")
                        .param("size", "20")
                        .param("sort", "name,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].id").value(departmentA.getId().toString()));

        mockMvc.perform(get("/api/v1/admin/departments")
                        .header("Authorization", bearer(systemAdmin))
                        .param("status", "UNKNOWN"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/admin/departments")
                        .header("Authorization", bearer(systemAdmin))
                        .param("facilityId", "not-a-uuid"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/admin/departments/{id}", UUID.randomUUID())
                        .header("Authorization", bearer(systemAdmin)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get(
                        "/api/v1/admin/facilities/{facilityId}/departments",
                        UUID.randomUUID()
                ).header("Authorization", bearer(systemAdmin)))
                .andExpect(status().isNotFound());
    }

    @Test
    void adminDepartmentReadsEnforceRoleAndAdminScope() throws Exception {
        mockMvc.perform(get("/api/v1/admin/departments")
                        .header("Authorization", bearer(user))
                        .param("status", "ALL"))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/admin/departments")
                        .header("Authorization", bearer(organizationAdmin))
                        .param("status", "ALL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].id").value(departmentA.getId().toString()));

        mockMvc.perform(get("/api/v1/admin/departments")
                        .header("Authorization", bearer(facilityAdmin))
                        .param("status", "ALL"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].id").value(departmentA.getId().toString()));

        mockMvc.perform(get("/api/v1/admin/departments")
                        .header("Authorization", bearer(organizationAdmin))
                        .param("facilityId", facilityA.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].id").value(departmentA.getId().toString()));

        mockMvc.perform(get("/api/v1/admin/departments")
                        .header("Authorization", bearer(facilityAdmin))
                        .param("facilityId", facilityA.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].id").value(departmentA.getId().toString()));

        mockMvc.perform(get("/api/v1/admin/departments")
                        .header("Authorization", bearer(organizationAdmin))
                        .param("facilityId", facilityB.getId().toString()))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/departments")
                        .header("Authorization", bearer(facilityAdmin))
                        .param("facilityId", facilityB.getId().toString()))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/admin/departments/{id}", departmentB.getId())
                        .header("Authorization", bearer(organizationAdmin)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/departments/{id}", departmentB.getId())
                        .header("Authorization", bearer(facilityAdmin)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(
                        "/api/v1/admin/facilities/{facilityId}/departments",
                        facilityB.getId()
                ).header("Authorization", bearer(organizationAdmin)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(
                        "/api/v1/admin/facilities/{facilityId}/departments",
                        facilityB.getId()
                ).header("Authorization", bearer(facilityAdmin)))
                .andExpect(status().isForbidden());
    }

    @Test
    void departmentStatusEndpointReactivatesAndAuditsInactiveDepartment() throws Exception {
        Department inactiveDepartment = new Department(
                facilityA,
                "Reactivation Department",
                null
        );
        inactiveDepartment.changeStatus(RecordStatus.INACTIVE);
        inactiveDepartment = departmentRepository.saveAndFlush(inactiveDepartment);
        UUID departmentId = inactiveDepartment.getId();

        mockMvc.perform(patch("/api/v1/departments/{id}/status", departmentId)
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACTIVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(departmentId.toString()))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));

        assertThat(auditRecordRepository.countByActionAndResultAndResourceId(
                "DEPARTMENT_STATUS_CHANGE",
                "SUCCESS",
                departmentId.toString()
        )).isEqualTo(1);
    }

    @Test
    void systemAdminCanCreateUpdateChangeStatusAndDeactivateDepartment() throws Exception {
        String createResponse = responseBody(post("/api/v1/departments")
                .header("Authorization", bearer(systemAdmin))
                .contentType(MediaType.APPLICATION_JSON)
                .content(departmentBody(facilityA.getId(), "Created Department", "Initial")), 201);
        UUID createdId = UUID.fromString(com.jayway.jsonpath.JsonPath.read(createResponse, "$.data.id"));

        mockMvc.perform(put("/api/v1/departments/{id}", createdId)
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(departmentBody(facilityB.getId(), "Moved Department", "Updated description")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.facilityId").value(facilityB.getId().toString()))
                .andExpect(jsonPath("$.data.description").value("Updated description"));
        mockMvc.perform(patch("/api/v1/departments/{id}/status", createdId)
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"INACTIVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("INACTIVE"));
        mockMvc.perform(delete("/api/v1/departments/{id}", createdId)
                        .header("Authorization", bearer(systemAdmin)))
                .andExpect(status().isNoContent());

        entityManager.flush();
        entityManager.clear();
        Department persisted = departmentRepository.findById(createdId).orElseThrow();
        assertThat(persisted.getFacility().getId()).isEqualTo(facilityB.getId());
        assertThat(persisted.getStatus()).isEqualTo(RecordStatus.INACTIVE);
    }

    @Test
    void organizationAndFacilityAdminsCanWriteWithinCurrentScopes() throws Exception {
        mockMvc.perform(put("/api/v1/organizations/{id}", organizationA.getId())
                        .header("Authorization", bearer(organizationAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(organizationBody("Organization A Updated", "org-a-updated@example.test", null)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Organization A Updated"));

        mockMvc.perform(put("/api/v1/facilities/{id}", facilityA.getId())
                        .header("Authorization", bearer(organizationAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(facilityBody(organizationA.getId(),
                                "Facility Updated by Organization Admin", "Organization Admin Address")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.organizationId").value(organizationA.getId().toString()))
                .andExpect(jsonPath("$.data.name").value("Facility Updated by Organization Admin"));

        mockMvc.perform(put("/api/v1/facilities/{id}", facilityA.getId())
                        .header("Authorization", bearer(facilityAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(facilityBody(organizationA.getId(),
                                "Facility Updated by Facility Admin", "Facility Admin Address")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.organizationId").value(organizationA.getId().toString()))
                .andExpect(jsonPath("$.data.name").value("Facility Updated by Facility Admin"));

        String facilityResponse = responseBody(post("/api/v1/facilities")
                .header("Authorization", bearer(organizationAdmin))
                .contentType(MediaType.APPLICATION_JSON)
                .content(facilityBody(organizationA.getId(), "Org Created Facility", "Address Org")), 201);
        UUID orgFacilityId = UUID.fromString(com.jayway.jsonpath.JsonPath.read(facilityResponse, "$.data.id"));

        String departmentResponse = responseBody(post("/api/v1/departments")
                .header("Authorization", bearer(facilityAdmin))
                .contentType(MediaType.APPLICATION_JSON)
                .content(departmentBody(facilityA.getId(), "Facility Created Department", null)), 201);
        UUID facilityDepartmentId = UUID.fromString(
                com.jayway.jsonpath.JsonPath.read(departmentResponse, "$.data.id")
        );

        mockMvc.perform(put("/api/v1/departments/{id}", departmentA.getId())
                        .header("Authorization", bearer(facilityAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(departmentBody(facilityA.getId(), "Department A Updated", "Scoped update")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("Department A Updated"));

        mockMvc.perform(patch("/api/v1/facilities/{id}/status", facilityA.getId())
                        .header("Authorization", bearer(facilityAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"INACTIVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("INACTIVE"));

        long organizationsBeforeDeniedRequests = organizationRepository.count();
        long facilitiesBeforeDeniedRequests = facilityRepository.count();
        long departmentsBeforeDeniedRequests = departmentRepository.count();

        mockMvc.perform(put("/api/v1/facilities/{id}", orgFacilityId)
                        .header("Authorization", bearer(facilityAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(facilityBody(organizationA.getId(),
                                "Facility Admin Other Facility Update", "Rejected Address")))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/v1/organizations/{id}", organizationB.getId())
                        .header("Authorization", bearer(organizationAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(organizationBody("Out Of Scope Org", null, null)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/organizations")
                        .header("Authorization", bearer(organizationAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(organizationBody("Org Admin Cannot Create Org", null, null)))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/v1/facilities/{id}", facilityB.getId())
                        .header("Authorization", bearer(organizationAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(facilityBody(organizationB.getId(), "Out Of Scope Facility", "Address")))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/v1/facilities/{id}", facilityA.getId())
                        .header("Authorization", bearer(organizationAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(facilityBody(organizationB.getId(),
                                "Organization Admin Cross-Org Move", "Rejected Address")))
                .andExpect(status().isForbidden());
        mockMvc.perform(put("/api/v1/facilities/{id}", facilityA.getId())
                        .header("Authorization", bearer(facilityAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(facilityBody(organizationB.getId(),
                                "Facility Admin Cross-Org Move", "Rejected Address")))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/facilities")
                        .header("Authorization", bearer(facilityAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(facilityBody(organizationA.getId(), "Facility Admin Cannot Create Facility",
                                "Address")))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/departments")
                        .header("Authorization", bearer(organizationAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(departmentBody(facilityB.getId(), "Out Of Scope Department", null)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/v1/departments")
                        .header("Authorization", bearer(facilityAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(departmentBody(facilityB.getId(), "Other Facility Department", null)))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/organizations/{id}", organizationB.getId())
                        .header("Authorization", bearer(organizationAdmin)))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/facilities/{id}", facilityB.getId())
                        .header("Authorization", bearer(organizationAdmin)))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/v1/departments/{id}", departmentB.getId())
                        .header("Authorization", bearer(facilityAdmin)))
                .andExpect(status().isForbidden());

        entityManager.flush();
        entityManager.clear();
        assertThat(organizationRepository.count()).isEqualTo(organizationsBeforeDeniedRequests);
        assertThat(facilityRepository.count()).isEqualTo(facilitiesBeforeDeniedRequests);
        assertThat(departmentRepository.count()).isEqualTo(departmentsBeforeDeniedRequests);
        assertThat(facilityRepository.findById(orgFacilityId)).isPresent();
        assertThat(departmentRepository.findById(facilityDepartmentId)).isPresent();
        Facility unchangedFacilityA = facilityRepository.findById(facilityA.getId()).orElseThrow();
        assertThat(unchangedFacilityA.getOrganization().getId()).isEqualTo(organizationA.getId());
        assertThat(unchangedFacilityA.getName()).isEqualTo("Facility Updated by Facility Admin");
        assertThat(unchangedFacilityA.getAddress()).isEqualTo("Facility Admin Address");
        Facility unchangedOtherFacility = facilityRepository.findById(orgFacilityId).orElseThrow();
        assertThat(unchangedOtherFacility.getOrganization().getId()).isEqualTo(organizationA.getId());
        assertThat(unchangedOtherFacility.getName()).isEqualTo("Org Created Facility");
        assertThat(organizationRepository.findById(organizationB.getId()).orElseThrow().getName())
                .isEqualTo("Write Test Organization B");

        mockMvc.perform(delete("/api/v1/departments/{id}", facilityDepartmentId)
                        .header("Authorization", bearer(facilityAdmin)))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/v1/facilities/{id}", facilityA.getId())
                        .header("Authorization", bearer(facilityAdmin)))
                .andExpect(status().isNoContent());
        mockMvc.perform(delete("/api/v1/organizations/{id}", organizationA.getId())
                        .header("Authorization", bearer(organizationAdmin)))
                .andExpect(status().isNoContent());

        entityManager.flush();
        entityManager.clear();
        assertThat(departmentRepository.findById(facilityDepartmentId).orElseThrow().getStatus())
                .isEqualTo(RecordStatus.INACTIVE);
        assertThat(facilityRepository.findById(facilityA.getId()).orElseThrow().getStatus())
                .isEqualTo(RecordStatus.INACTIVE);
        assertThat(organizationRepository.findById(organizationA.getId()).orElseThrow().getStatus())
                .isEqualTo(RecordStatus.INACTIVE);
    }

    @Test
    void userCannotCallAnyMasterDataWriteRouteAndRejectedRequestsDoNotChangeFixtures() throws Exception {
        long organizationCount = organizationRepository.count();
        long facilityCount = facilityRepository.count();
        long departmentCount = departmentRepository.count();

        for (MockHttpServletRequestBuilder request : validWriteRequests()) {
            mockMvc.perform(request.header("Authorization", bearer(user)))
                    .andExpect(status().isForbidden());
        }

        entityManager.flush();
        entityManager.clear();
        assertThat(organizationRepository.count()).isEqualTo(organizationCount);
        assertThat(facilityRepository.count()).isEqualTo(facilityCount);
        assertThat(departmentRepository.count()).isEqualTo(departmentCount);
        assertThat(organizationRepository.findById(organizationA.getId()).orElseThrow().getName())
                .isEqualTo("Write Test Organization A");
        assertThat(facilityRepository.findById(facilityA.getId()).orElseThrow().getName())
                .isEqualTo("Write Test Facility A");
        assertThat(departmentRepository.findById(departmentA.getId()).orElseThrow().getName())
                .isEqualTo("Write Test Department A");
    }

    @Test
    void invalidDuplicateMissingParentAndMissingResourceRequestsReturnExpectedStatuses() throws Exception {
        long organizationCount = organizationRepository.count();
        long facilityCount = facilityRepository.count();
        long departmentCount = departmentRepository.count();

        mockMvc.perform(post("/api/v1/organizations")
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\" \",\"email\":\"bad-email\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errors").isNotEmpty());
        mockMvc.perform(post("/api/v1/organizations")
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(organizationBody("Write Test Organization A", null, null)))
                .andExpect(status().isConflict());
        mockMvc.perform(put("/api/v1/organizations/{id}", UUID.randomUUID())
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(organizationBody("Missing Org", null, null)))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/v1/facilities")
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(facilityBody(UUID.randomUUID(), "Missing Organization Facility", "Address")))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/facilities")
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(facilityBody(organizationA.getId(), "Write Test Facility A", "Duplicate")))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/v1/facilities")
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(facilityBody(organizationA.getId(), "Invalid Facility", " ")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/v1/facilities/{id}", facilityA.getId())
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(facilityBody(UUID.randomUUID(), "Invalid Parent Update", "Address")))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/v1/departments")
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(departmentBody(UUID.randomUUID(), "Missing Facility Department", null)))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/departments")
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(departmentBody(facilityA.getId(), "Write Test Department A", null)))
                .andExpect(status().isConflict());
        mockMvc.perform(post("/api/v1/departments")
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(departmentBody(facilityA.getId(), " ", null)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/v1/departments/{id}", departmentA.getId())
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(departmentBody(UUID.randomUUID(), "Invalid Parent Update", null)))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch("/api/v1/departments/{id}/status", departmentA.getId())
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"NOT_A_STATUS\"}"))
                .andExpect(status().isBadRequest());

        assertMissingResourceWrites(UUID.randomUUID());

        entityManager.flush();
        entityManager.clear();
        assertThat(organizationRepository.count()).isEqualTo(organizationCount);
        assertThat(facilityRepository.count()).isEqualTo(facilityCount);
        assertThat(departmentRepository.count()).isEqualTo(departmentCount);
        assertThat(facilityRepository.findById(facilityA.getId()).orElseThrow()
                .getOrganization().getId()).isEqualTo(organizationA.getId());
        assertThat(departmentRepository.findById(departmentA.getId()).orElseThrow()
                .getFacility().getId()).isEqualTo(facilityA.getId());
    }

    private void assertMissingResourceWrites(UUID missingId) throws Exception {
        String orgBody = organizationBody("Missing", null, null);
        String facilityBody = facilityBody(organizationA.getId(), "Missing", "Address");
        String departmentBody = departmentBody(facilityA.getId(), "Missing", null);

        mockMvc.perform(put("/api/v1/organizations/{id}", missingId)
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(orgBody))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch("/api/v1/organizations/{id}/status", missingId)
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACTIVE\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/organizations/{id}", missingId)
                        .header("Authorization", bearer(systemAdmin)))
                .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/v1/facilities/{id}", missingId)
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(facilityBody))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch("/api/v1/facilities/{id}/status", missingId)
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACTIVE\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/facilities/{id}", missingId)
                        .header("Authorization", bearer(systemAdmin)))
                .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/v1/departments/{id}", missingId)
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(departmentBody))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch("/api/v1/departments/{id}/status", missingId)
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACTIVE\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/departments/{id}", missingId)
                        .header("Authorization", bearer(systemAdmin)))
                .andExpect(status().isNotFound());
    }

    private List<MockHttpServletRequestBuilder> validWriteRequests() {
        return List.of(
                post("/api/v1/organizations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(organizationBody("Denied Organization", null, null)),
                put("/api/v1/organizations/{id}", organizationA.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(organizationBody("Denied Organization Update", null, null)),
                patch("/api/v1/organizations/{id}/status", organizationA.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"INACTIVE\"}"),
                delete("/api/v1/organizations/{id}", organizationA.getId()),
                post("/api/v1/facilities")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(facilityBody(organizationA.getId(), "Denied Facility", "Address")),
                put("/api/v1/facilities/{id}", facilityA.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(facilityBody(organizationA.getId(), "Denied Facility Update", "Address")),
                patch("/api/v1/facilities/{id}/status", facilityA.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"INACTIVE\"}"),
                delete("/api/v1/facilities/{id}", facilityA.getId()),
                post("/api/v1/departments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(departmentBody(facilityA.getId(), "Denied Department", null)),
                put("/api/v1/departments/{id}", departmentA.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(departmentBody(facilityA.getId(), "Denied Department Update", null)),
                patch("/api/v1/departments/{id}/status", departmentA.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"INACTIVE\"}"),
                delete("/api/v1/departments/{id}", departmentA.getId())
        );
    }

    private Account saveAdmin(String name, AdminScope scope, UUID organizationId, UUID facilityId) {
        Account account = new Account(
                name + "-" + UUID.randomUUID() + "@example.test",
                TEST_HASH,
                name,
                null
        );
        account.assignAdminScope(scope, organizationId, facilityId);
        account.changeStatus(AccountStatus.ACTIVE);
        return accountRepository.saveAndFlush(account);
    }

    private Account saveUser(String name) {
        Account account = new Account(name + "-" + UUID.randomUUID() + "@example.test", TEST_HASH, name, null);
        account.setRoles(Set.of(AccountRole.ROLE_USER));
        account.changeStatus(AccountStatus.ACTIVE);
        return accountRepository.saveAndFlush(account);
    }

    private String organizationBody(String name, String email, String phone) {
        return "{\"name\":\"" + name + "\",\"email\":"
                + (email == null ? "null" : "\"" + email + "\"")
                + ",\"phone\":" + (phone == null ? "null" : "\"" + phone + "\"") + "}";
    }

    private String facilityBody(UUID organizationId, String name, String address) {
        return "{\"organizationId\":\"" + organizationId + "\",\"name\":\"" + name
                + "\",\"address\":\"" + address + "\",\"email\":null,\"phone\":null}";
    }

    private String departmentBody(UUID facilityId, String name, String description) {
        return "{\"facilityId\":\"" + facilityId + "\",\"name\":\"" + name + "\",\"description\":"
                + (description == null ? "null" : "\"" + description + "\"") + "}";
    }

    private String bearer(Account account) {
        return "Bearer " + jwtService.generateAccessToken(account);
    }

    private String responseBody(MockHttpServletRequestBuilder request, int expectedStatus) throws Exception {
        return mockMvc.perform(request)
                .andExpect(status().is(expectedStatus))
                .andExpect(jsonPath("$.success").value(true))
                .andReturn()
                .getResponse()
                .getContentAsString();
    }
}
