package org.example.queuecarebackend.doctor;

import org.example.queuecarebackend.department.entity.Department;
import org.example.queuecarebackend.department.repository.DepartmentRepository;
import org.example.queuecarebackend.doctor.entity.DoctorFacility;
import org.example.queuecarebackend.doctor.repository.DoctorFacilityRepository;
import org.example.queuecarebackend.doctor.repository.DoctorRepository;
import org.example.queuecarebackend.facility.entity.Facility;
import org.example.queuecarebackend.facility.repository.FacilityRepository;
import org.example.queuecarebackend.identity.entity.Account;
import org.example.queuecarebackend.identity.entity.AccountRole;
import org.example.queuecarebackend.identity.entity.AccountStatus;
import org.example.queuecarebackend.identity.entity.AdminScope;
import org.example.queuecarebackend.identity.repository.AccountRepository;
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
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@org.springframework.test.context.ContextConfiguration(
        initializers = org.example.queuecarebackend.testsupport.H2DatasourceIsolationGuard.class
)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK, properties = {
        "spring.datasource.url=jdbc:h2:mem:doctor-management-api;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "queuecare.jwt.secret=test-only-doctor-management-api-secret"
})
@AutoConfigureMockMvc
@Transactional
class DoctorManagementApiIntegrationTest {
    @Autowired private MockMvc mockMvc;
    @Autowired private OrganizationRepository organizationRepository;
    @Autowired private FacilityRepository facilityRepository;
    @Autowired private DepartmentRepository departmentRepository;
    @Autowired private DoctorRepository doctorRepository;
    @Autowired private DoctorFacilityRepository doctorFacilityRepository;
    @Autowired private AccountRepository accountRepository;
    @Autowired private JwtService jwtService;

    private Facility facilityA;
    private Facility facilityB;
    private Department departmentA;
    private Department departmentB;
    private Account systemAdmin;
    private Account organizationAdmin;
    private Account facilityAdminB;
    private Account user;

    @BeforeEach
    void setUp() {
        Organization organizationA = organizationRepository.saveAndFlush(
                new Organization("Doctor Test Organization A", null, null)
        );
        Organization organizationB = organizationRepository.saveAndFlush(
                new Organization("Doctor Test Organization B", null, null)
        );
        facilityA = facilityRepository.saveAndFlush(
                new Facility(organizationA, "Doctor Test Facility A", "Address A", null, null)
        );
        facilityB = facilityRepository.saveAndFlush(
                new Facility(organizationB, "Doctor Test Facility B", "Address B", null, null)
        );
        departmentA = departmentRepository.saveAndFlush(
                new Department(facilityA, "Doctor Test Department A", null)
        );
        departmentB = departmentRepository.saveAndFlush(
                new Department(facilityB, "Doctor Test Department B", null)
        );
        systemAdmin = saveAdmin("system", AdminScope.SYSTEM, null, null);
        organizationAdmin = saveAdmin(
                "organization", AdminScope.ORGANIZATION, organizationA.getId(), null
        );
        facilityAdminB = saveAdmin(
                "facility-b", AdminScope.FACILITY, organizationB.getId(), facilityB.getId()
        );
        user = new Account("doctor-test-user-" + UUID.randomUUID() + "@example.test",
                "test-hash", "Ordinary User", null);
        user.setRoles(Set.of(AccountRole.ROLE_USER));
        user.changeStatus(AccountStatus.ACTIVE);
        user = accountRepository.saveAndFlush(user);
    }

    @Test
    void doctorManagementEnforcesScopeAndRoleAndSupportsScheduleConflictChecks() throws Exception {
        String createJson = """
                {
                  "doctorCode":"DR-TEST-1",
                  "fullName":"Dr Test",
                  "assignments":[
                    {"facilityId":"%s","departmentId":"%s","startDate":"%s"},
                    {"facilityId":"%s","departmentId":"%s","startDate":"%s"}
                  ]
                }
                """.formatted(
                facilityA.getId(), departmentA.getId(), LocalDate.now(),
                facilityB.getId(), departmentB.getId(), LocalDate.now()
        );
        String doctorBody = mockMvc.perform(post("/api/v1/admin/doctors")
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.fullName").value("Dr Test"))
                .andReturn().getResponse().getContentAsString();
        UUID doctorId = UUID.fromString(com.jayway.jsonpath.JsonPath.read(doctorBody, "$.data.id"));

        mockMvc.perform(post("/api/v1/admin/doctors/{id}/account", doctorId)
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountId\":\"" + user.getId() + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accountId").value(user.getId().toString()));
        mockMvc.perform(get("/api/v1/doctors/me")
                        .header("Authorization", bearer(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(doctorId.toString()));
        mockMvc.perform(patch("/api/v1/doctors/me")
                        .header("Authorization", bearer(user))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Dr Updated\",\"phone\":\"+12025550123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullName").value("Dr Updated"));

        mockMvc.perform(get("/api/v1/admin/doctors/{id}", doctorId)
                        .header("Authorization", bearer(organizationAdmin)))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/admin/doctors/{id}", doctorId)
                        .header("Authorization", bearer(facilityAdminB)))
                .andExpect(status().isOk());
        Account otherFacilityAdmin = saveAdmin(
                "facility-other", AdminScope.FACILITY,
                facilityA.getOrganization().getId(), UUID.randomUUID()
        );
        mockMvc.perform(get("/api/v1/admin/doctors/{id}", doctorId)
                        .header("Authorization", bearer(otherFacilityAdmin)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/doctors/{id}", doctorId)
                        .header("Authorization", bearer(user)))
                .andExpect(status().isForbidden());

        DoctorFacility assignment = doctorFacilityRepository.findAllByDoctorIdOrderByCreatedAtAsc(doctorId)
                .stream().filter(item -> item.getFacility().getId().equals(facilityA.getId()))
                .findFirst().orElseThrow();
        String firstSchedule = scheduleBody(assignment.getId(), departmentA.getId(), "09:00", "12:00");
        mockMvc.perform(post("/api/v1/admin/doctors/{id}/schedules", doctorId)
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(firstSchedule))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/admin/doctors/{id}/schedules", doctorId)
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(scheduleBody(assignment.getId(), departmentA.getId(), "11:00", "13:00")))
                .andExpect(status().isConflict());
    }

    private String scheduleBody(UUID assignmentId, UUID departmentId, String start, String end) {
        return """
                {
                  "doctorFacilityId":"%s",
                  "departmentId":"%s",
                  "dayOfWeek":1,
                  "startTime":"%s",
                  "endTime":"%s",
                  "effectiveFrom":"%s",
                  "maxPatients":12
                }
                """.formatted(assignmentId, departmentId, start, end, LocalDate.now());
    }

    private Account saveAdmin(String label, AdminScope scope, UUID organizationId, UUID facilityId) {
        Account account = new Account(
                "doctor-test-" + label + "-" + UUID.randomUUID() + "@example.test",
                "test-hash", label, null
        );
        account.assignAdminScope(scope, organizationId, facilityId);
        account.changeStatus(AccountStatus.ACTIVE);
        return accountRepository.saveAndFlush(account);
    }

    private String bearer(Account account) {
        return "Bearer " + jwtService.generateAccessToken(account);
    }
}
