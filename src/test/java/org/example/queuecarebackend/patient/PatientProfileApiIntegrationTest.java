package org.example.queuecarebackend.patient;

import org.example.queuecarebackend.identity.entity.Account;
import org.example.queuecarebackend.identity.entity.AccountRole;
import org.example.queuecarebackend.identity.entity.AccountStatus;
import org.example.queuecarebackend.identity.entity.AdminScope;
import org.example.queuecarebackend.identity.repository.AccountRepository;
import org.example.queuecarebackend.identity.security.AccountPrincipal;
import org.example.queuecarebackend.identity.security.JwtService;
import org.example.queuecarebackend.patient.service.PatientProfileService;
import org.example.queuecarebackend.patient.entity.PatientGender;
import org.example.queuecarebackend.patient.entity.PatientProfile;
import org.example.queuecarebackend.patient.entity.PatientProfileStatus;
import org.example.queuecarebackend.patient.repository.PatientProfileRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterEach;
import jakarta.persistence.EntityManager;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@org.springframework.test.context.ContextConfiguration(initializers = org.example.queuecarebackend.testsupport.H2DatasourceIsolationGuard.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK, properties = {
        "spring.datasource.url=jdbc:h2:mem:patient-profile;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false"
})
@AutoConfigureMockMvc
@Transactional
class PatientProfileApiIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private PatientProfileRepository patientProfileRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private PatientProfileService patientProfileService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void userCanCreateOwnPatientProfile() throws Exception {
        Account owner = createUser();

        mockMvc.perform(post("/api/v1/patients")
                        .header("Authorization", bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accountId").value(owner.getId().toString()))
                .andExpect(jsonPath("$.data.patientCode").isString())
                .andExpect(jsonPath("$.data.fullName").value("Test Patient"))
                .andExpect(jsonPath("$.data.gender").value("UNKNOWN"))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void generatedPatientCodesAreUniqueAndDoNotContainPersonalData() throws Exception {
        Account owner = createUser();
        String firstBody = mockMvc.perform(post("/api/v1/patients")
                        .header("Authorization", bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody()))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String secondBody = mockMvc.perform(post("/api/v1/patients")
                        .header("Authorization", bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody()))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        String firstCode = com.jayway.jsonpath.JsonPath.read(firstBody, "$.data.patientCode");
        String secondCode = com.jayway.jsonpath.JsonPath.read(secondBody, "$.data.patientCode");
        assertThat(firstCode).isNotEqualTo(secondCode);
        assertThat(firstCode).startsWith("PT-");
        assertThat(firstCode).doesNotContain("Test Patient", owner.getEmail());
    }

    @Test
    void userOnlySeesProfilesOwnedByTheirAccount() throws Exception {
        Account owner = createUser();
        Account otherOwner = createUser();
        PatientProfile ownProfile = saveProfile(owner, "Own Patient");
        PatientProfile otherProfile = saveProfile(otherOwner, "Other Patient");

        mockMvc.perform(get("/api/v1/patients")
                        .header("Authorization", bearer(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(content().string(containsString(ownProfile.getId().toString())))
                .andExpect(content().string(not(containsString(otherProfile.getId().toString()))));
    }

    @Test
    void userCannotReadAnotherAccountsProfileAndMissingIdsLookTheSame() throws Exception {
        Account owner = createUser();
        Account otherOwner = createUser();
        PatientProfile otherProfile = saveProfile(otherOwner, "Private Patient");

        String foreignResponse = mockMvc.perform(get("/api/v1/patients/{id}", otherProfile.getId())
                        .header("Authorization", bearer(owner)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Không tìm thấy hồ sơ bệnh nhân"))
                .andExpect(jsonPath("$.data").value(nullValue()))
                .andExpect(jsonPath("$.errors").isEmpty())
                .andReturn().getResponse().getContentAsString();
        String missingResponse = mockMvc.perform(get("/api/v1/patients/{id}", UUID.randomUUID())
                        .header("Authorization", bearer(owner)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Không tìm thấy hồ sơ bệnh nhân"))
                .andReturn().getResponse().getContentAsString();

        assertThat(foreignResponse).doesNotContain("Private Patient", otherOwner.getEmail());
        assertThat(missingResponse).doesNotContain("Private Patient");
    }

    @Test
    void userCannotPatchAnotherAccountsProfile() throws Exception {
        Account owner = createUser();
        PatientProfile otherProfile = saveProfile(createUser(), "Private Patient");

        mockMvc.perform(patch("/api/v1/patients/{id}", otherProfile.getId())
                        .header("Authorization", bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Changed Patient\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Không tìm thấy hồ sơ bệnh nhân"));

        PatientProfile unchanged = patientProfileRepository.findById(otherProfile.getId()).orElseThrow();
        assertThat(unchanged.getFullName()).isEqualTo("Private Patient");
    }

    @Test
    void userCannotForgeOwnerOrUpdateProtectedProfileFields() throws Exception {
        Account owner = createUser();
        Account otherOwner = createUser();
        String forgedOwnerResponse = mockMvc.perform(post("/api/v1/patients")
                        .header("Authorization", bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBodyWithAccountId(otherOwner.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.accountId").value(owner.getId().toString()))
                .andReturn().getResponse().getContentAsString();
        String profileId = com.jayway.jsonpath.JsonPath.read(forgedOwnerResponse, "$.data.id");
        PatientProfile profile = patientProfileRepository.findById(UUID.fromString(profileId)).orElseThrow();
        String originalCode = profile.getPatientCode();

        mockMvc.perform(patch("/api/v1/patients/{id}", profileId)
                        .header("Authorization", bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Updated Patient\",\"patientCode\":\"FORGED\","
                                + "\"accountId\":\"" + otherOwner.getId()
                                + "\",\"status\":\"INACTIVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullName").value("Updated Patient"))
                .andExpect(jsonPath("$.data.patientCode").value(originalCode))
                .andExpect(jsonPath("$.data.accountId").value(owner.getId().toString()))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));

        PatientProfile updated = patientProfileRepository.findById(profile.getId()).orElseThrow();
        assertThat(updated.getAccountId()).isEqualTo(owner.getId());
        assertThat(updated.getPatientCode()).isEqualTo(originalCode);
        assertThat(updated.getStatus()).isEqualTo(PatientProfileStatus.ACTIVE);
    }

    @Test
    void userCannotCallAdminApi() throws Exception {
        Account owner = createUser();

        mockMvc.perform(get("/api/v1/admin/patients")
                        .header("Authorization", bearer(owner)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.data").value(nullValue()));
    }

    @Test
    void userServiceRejectsAccountsWithoutUserRole() {
        Account adminOnly = createAdmin(AdminScope.SYSTEM);
        AccountPrincipal principal = new AccountPrincipal(adminOnly);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities())
        );

        assertThatThrownBy(() -> patientProfileService.findAllForCurrentUser(PageRequest.of(0, 20)))
                .isInstanceOf(org.example.queuecarebackend.common.exception.BusinessException.class);
    }

    @Test
    void systemAdminCanListReadCreateUpdateAndChangeStatus() throws Exception {
        Account admin = createAdmin(AdminScope.SYSTEM);
        Account owner = createUser();
        PatientProfile existing = saveProfile(owner, "Admin Managed Patient");
        String token = bearer(admin);

        mockMvc.perform(get("/api/v1/admin/patients").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1));
        mockMvc.perform(get("/api/v1/admin/patients/{id}", existing.getId()).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(existing.getId().toString()));

        String createdResponse = mockMvc.perform(post("/api/v1/admin/patients")
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(adminCreateBody(owner.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.accountId").value(owner.getId().toString()))
                .andReturn().getResponse().getContentAsString();
        String createdId = com.jayway.jsonpath.JsonPath.read(createdResponse, "$.data.id");

        mockMvc.perform(patch("/api/v1/admin/patients/{id}", createdId)
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Admin Updated Patient\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullName").value("Admin Updated Patient"));

        mockMvc.perform(patch("/api/v1/admin/patients/{id}/status", createdId)
                        .header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"INACTIVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("INACTIVE"));
    }

    @Test
    void patchResponsesContainThePersistedUpdatedAtForOwnerAndAdminEndpoints() throws Exception {
        Account owner = createUser();
        Account admin = createAdmin(AdminScope.SYSTEM);
        PatientProfile profile = saveProfile(owner, "Timestamp Patient");
        String adminToken = bearer(admin);

        Thread.sleep(3);
        String ownerUpdate = mockMvc.perform(patch("/api/v1/patients/{id}", profile.getId())
                        .header("Authorization", bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Owner Updated Patient\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertResponseTimestampMatchesStoredProfile(ownerUpdate, profile);

        Thread.sleep(3);
        String adminUpdate = mockMvc.perform(patch("/api/v1/admin/patients/{id}", profile.getId())
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Admin Updated Patient\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertResponseTimestampMatchesStoredProfile(adminUpdate, profile);

        Thread.sleep(3);
        String statusUpdate = mockMvc.perform(patch(
                        "/api/v1/admin/patients/{id}/status", profile.getId())
                        .header("Authorization", adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"INACTIVE\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertResponseTimestampMatchesStoredProfile(statusUpdate, profile);
    }

    @Test
    void organizationAndFacilityAdminsCannotUseSystemAdminApi() throws Exception {
        Account organizationAdmin = createAdmin(AdminScope.ORGANIZATION);
        Account facilityAdmin = createAdmin(AdminScope.FACILITY);
        Account owner = createUser();
        PatientProfile existing = saveProfile(owner, "Protected Patient");
        long originalProfileCount = patientProfileRepository.count();
        String originalName = existing.getFullName();
        PatientProfileStatus originalStatus = existing.getStatus();

        for (Account scopedAdmin : Set.of(organizationAdmin, facilityAdmin)) {
            String token = bearer(scopedAdmin);
            mockMvc.perform(get("/api/v1/admin/patients")
                            .header("Authorization", token))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.success").value(false));
            mockMvc.perform(get("/api/v1/admin/patients/{id}", existing.getId())
                            .header("Authorization", token))
                    .andExpect(status().isForbidden());
            mockMvc.perform(post("/api/v1/admin/patients")
                            .header("Authorization", token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(adminCreateBody(owner.getId())))
                    .andExpect(status().isForbidden());
            mockMvc.perform(patch("/api/v1/admin/patients/{id}", existing.getId())
                            .header("Authorization", token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"fullName\":\"Unauthorized Patient Update\"}"))
                    .andExpect(status().isForbidden());
            mockMvc.perform(patch("/api/v1/admin/patients/{id}/status", existing.getId())
                            .header("Authorization", token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"status\":\"INACTIVE\"}"))
                    .andExpect(status().isForbidden());
        }

        entityManager.flush();
        entityManager.clear();
        PatientProfile unchanged = patientProfileRepository.findById(existing.getId()).orElseThrow();
        assertThat(patientProfileRepository.count()).isEqualTo(originalProfileCount);
        assertThat(unchanged.getFullName()).isEqualTo(originalName);
        assertThat(unchanged.getStatus()).isEqualTo(originalStatus);
        assertThat(unchanged.getAccountId()).isEqualTo(owner.getId());
    }

    @Test
    void anonymousCannotAccessPatientApi() throws Exception {
        mockMvc.perform(get("/api/v1/patients"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.data").value(nullValue()));
    }

    @Test
    void futureDateOfBirthIsRejected() throws Exception {
        Account owner = createUser();

        mockMvc.perform(post("/api/v1/patients")
                        .header("Authorization", bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBodyWithDate(LocalDate.now().plusDays(1))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errors[0].field").value("dateOfBirth"));
    }

    @Test
    void invalidEmailIsRejected() throws Exception {
        Account owner = createUser();

        mockMvc.perform(post("/api/v1/patients")
                        .header("Authorization", bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBodyWithEmail("not-an-email")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errors[0].field").value("email"));
    }

    @Test
    void inactiveProfilesRemainVisibleInOwnerHistory() throws Exception {
        Account admin = createAdmin(AdminScope.SYSTEM);
        Account owner = createUser();
        PatientProfile profile = saveProfile(owner, "Inactive Historical Patient");

        mockMvc.perform(patch("/api/v1/admin/patients/{id}/status", profile.getId())
                        .header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"INACTIVE\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/patients").header("Authorization", bearer(owner)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(content().string(containsString(profile.getId().toString())));
    }

    @Test
    void ownerListSupportsPagination() throws Exception {
        Account owner = createUser();
        saveProfile(owner, "Patient One");
        saveProfile(owner, "Patient Two");
        saveProfile(owner, "Patient Three");

        mockMvc.perform(get("/api/v1/patients")
                        .header("Authorization", bearer(owner))
                        .param("page", "0")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content.length()").value(2))
                .andExpect(jsonPath("$.data.page").value(0))
                .andExpect(jsonPath("$.data.size").value(2))
                .andExpect(jsonPath("$.data.totalElements").value(3))
                .andExpect(jsonPath("$.data.totalPages").value(2));
    }

    @Test
    void profileResponseDoesNotExposeAccountSecurityFields() throws Exception {
        Account owner = createUser();

        String response = mockMvc.perform(post("/api/v1/patients")
                        .header("Authorization", bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody()))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        assertThat(response).doesNotContain("password", "passwordHash", "refreshToken", "roles");
        assertThat(response).contains("\"success\"", "\"message\"", "\"data\"", "\"timestamp\"");
    }

    private Account createUser() {
        Account account = new Account(
                "patient-test-" + UUID.randomUUID() + "@example.com",
                "test-only-not-a-real-password-hash",
                "Test Account",
                null
        );
        account.changeStatus(AccountStatus.ACTIVE);
        account.setRoles(Set.of(AccountRole.ROLE_USER));
        return accountRepository.saveAndFlush(account);
    }

    private Account createAdmin(AdminScope scope) {
        Account account = new Account(
                "admin-test-" + UUID.randomUUID() + "@example.com",
                "test-only-not-a-real-password-hash",
                "Test Administrator",
                null
        );
        account.changeStatus(AccountStatus.ACTIVE);
        account.setRoles(Set.of(AccountRole.ROLE_ADMIN));
        UUID organizationId = scope == AdminScope.SYSTEM ? null : UUID.randomUUID();
        UUID facilityId = scope == AdminScope.FACILITY ? UUID.randomUUID() : null;
        account.assignAdminScope(scope, organizationId, facilityId);
        return accountRepository.saveAndFlush(account);
    }

    private PatientProfile saveProfile(Account owner, String fullName) {
        return patientProfileRepository.saveAndFlush(new PatientProfile(
                owner,
                "PT-" + UUID.randomUUID().toString().replace("-", ""),
                fullName,
                LocalDate.of(1990, 1, 1),
                PatientGender.UNKNOWN,
                null,
                null,
                null
        ));
    }

    private void assertResponseTimestampMatchesStoredProfile(String response, PatientProfile profile) {
        Instant responseTimestamp = Instant.parse(
                com.jayway.jsonpath.JsonPath.read(response, "$.data.updatedAt")
        );
        entityManager.refresh(profile);
        assertThat(responseTimestamp).isEqualTo(profile.getUpdatedAt());
    }

    private String bearer(Account account) {
        return "Bearer " + jwtService.generateAccessToken(account);
    }

    private String createBody() {
        return createBodyWithDate(LocalDate.of(1990, 1, 1));
    }

    private String createBodyWithDate(LocalDate dateOfBirth) {
        return "{\"fullName\":\"Test Patient\",\"dateOfBirth\":\"" + dateOfBirth
                + "\",\"phone\":\"+84912345678\",\"email\":\"patient@example.com\","
                + "\"address\":\"Test Address\"}";
    }

    private String createBodyWithEmail(String email) {
        return "{\"fullName\":\"Test Patient\",\"dateOfBirth\":\"1990-01-01\","
                + "\"email\":\"" + email + "\"}";
    }

    private String createBodyWithAccountId(UUID accountId) {
        return createBody().replace("\"address\":\"Test Address\"",
                "\"address\":\"Test Address\",\"accountId\":\"" + accountId + "\"");
    }

    private String adminCreateBody(UUID accountId) {
        return "{\"accountId\":\"" + accountId + "\",\"fullName\":\"Admin Created Patient\","
                + "\"dateOfBirth\":\"1990-01-01\",\"gender\":\"FEMALE\","
                + "\"email\":\"admin-created@example.com\"}";
    }
}
