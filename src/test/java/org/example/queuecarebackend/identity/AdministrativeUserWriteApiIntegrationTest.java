package org.example.queuecarebackend.identity;

import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@org.springframework.test.context.ContextConfiguration(initializers = org.example.queuecarebackend.testsupport.H2DatasourceIsolationGuard.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK, properties = {
        "spring.datasource.url=jdbc:h2:mem:admin-user-write-api;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "queuecare.jwt.secret=test-only-admin-user-write-api-secret"
})
@AutoConfigureMockMvc
@Transactional
class AdministrativeUserWriteApiIntegrationTest {
    private static final String ENDPOINT = "/api/v1/admin/users";
    private static final String INITIAL_PASSWORD = "Initial-Test-Password-123";
    private static final String RESET_PASSWORD = "Reset-Test-Password-456";
    private static final String TEST_HASH = "test-only-hash";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private FacilityRepository facilityRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private EntityManager entityManager;

    private Organization organizationA;
    private Organization organizationB;
    private Facility facilityA;
    private Facility facilityB;
    private Account systemAdmin;
    private Account organizationAdmin;
    private Account facilityAdmin;
    private Account user;
    private Account foreignUser;

    @BeforeEach
    void createSyntheticActorsAndScopes() {
        organizationA = organizationRepository.saveAndFlush(
                new Organization("Admin User Org A", null, null)
        );
        organizationB = organizationRepository.saveAndFlush(
                new Organization("Admin User Org B", null, null)
        );
        facilityA = facilityRepository.saveAndFlush(
                new Facility(organizationA, "Admin User Facility A", "Address A", null, null)
        );
        facilityB = facilityRepository.saveAndFlush(
                new Facility(organizationB, "Admin User Facility B", "Address B", null, null)
        );

        systemAdmin = saveAdmin("system", AdminScope.SYSTEM, null, null);
        organizationAdmin = saveAdmin(
                "organization-a", AdminScope.ORGANIZATION, organizationA.getId(), null
        );
        facilityAdmin = saveAdmin(
                "facility-a", AdminScope.FACILITY, organizationA.getId(), facilityA.getId()
        );
        user = saveUser("in-scope-user", organizationA.getId(), facilityA.getId());
        foreignUser = saveUser("out-of-scope-user", organizationB.getId(), facilityB.getId());
    }

    @Test
    void systemAdminCanCreateUpdateResetAssignRolesAndChangeStatusOverHttp() throws Exception {
        String email = "created-" + UUID.randomUUID() + "@example.test";
        String createResponse = responseBody(post(ENDPOINT)
                .header("Authorization", bearer(systemAdmin))
                .contentType(MediaType.APPLICATION_JSON)
                .content(createBody(email, INITIAL_PASSWORD, "Created User", AccountRole.ROLE_USER,
                        null, null, null)), 201);
        UUID createdId = UUID.fromString(JsonPath.read(createResponse, "$.data.id"));
        assertThat(String.valueOf((Object) JsonPath.read(createResponse, "$.data.email"))).isEqualTo(email);
        assertThat(createResponse).doesNotContain("passwordHash");
        assertThat(createResponse).doesNotContain(INITIAL_PASSWORD);

        mockMvc.perform(patch(ENDPOINT + "/" + createdId)
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Updated User\",\"phone\":\"0900000044\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.fullName").value("Updated User"));
        entityManager.flush();
        entityManager.clear();
        assertThat(accountRepository.findById(createdId).orElseThrow().getFullName())
                .isEqualTo("Updated User");

        mockMvc.perform(post(ENDPOINT + "/" + createdId + "/reset-password")
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newPassword\":\"" + RESET_PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
        entityManager.flush();
        entityManager.clear();
        Account reloaded = accountRepository.findById(createdId).orElseThrow();
        assertThat(passwordEncoder.matches(RESET_PASSWORD, reloaded.getPasswordHash())).isTrue();
        assertThat(passwordEncoder.matches(INITIAL_PASSWORD, reloaded.getPasswordHash())).isFalse();
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(email, RESET_PASSWORD)))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(email, INITIAL_PASSWORD)))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(patch(ENDPOINT + "/" + createdId + "/roles")
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roles\":[\"ROLE_ADMIN\"],\"adminScope\":\"ORGANIZATION\","
                                + "\"organizationId\":\"" + organizationA.getId()
                                + "\",\"facilityId\":null}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.adminScope").value("ORGANIZATION"));
        entityManager.flush();
        entityManager.clear();
        reloaded = accountRepository.findById(createdId).orElseThrow();
        assertThat(reloaded.getRoles()).contains(AccountRole.ROLE_ADMIN);
        assertThat(reloaded.getAdminScope()).isEqualTo(AdminScope.ORGANIZATION);
        assertThat(reloaded.getOrganizationId()).isEqualTo(organizationA.getId());

        mockMvc.perform(patch(ENDPOINT + "/" + createdId + "/status")
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"INACTIVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("INACTIVE"));
        entityManager.clear();
        assertThat(accountRepository.findById(createdId).orElseThrow().getStatus())
                .isEqualTo(AccountStatus.INACTIVE);
    }

    @Test
    void organizationAndFacilityAdminsCanCreateOnlyUsersWithinTheirScopes() throws Exception {
        String orgUserEmail = "org-created-" + UUID.randomUUID() + "@example.test";
        String orgResponse = responseBody(post(ENDPOINT)
                .header("Authorization", bearer(organizationAdmin))
                .contentType(MediaType.APPLICATION_JSON)
                .content(createBody(orgUserEmail, INITIAL_PASSWORD, "Org Created", AccountRole.ROLE_USER,
                        null, organizationA.getId(), null)), 201);
        UUID orgUserId = UUID.fromString(JsonPath.read(orgResponse, "$.data.id"));

        String facilityUserEmail = "facility-created-" + UUID.randomUUID() + "@example.test";
        String facilityResponse = responseBody(post(ENDPOINT)
                .header("Authorization", bearer(facilityAdmin))
                .contentType(MediaType.APPLICATION_JSON)
                .content(createBody(facilityUserEmail, INITIAL_PASSWORD, "Facility Created", AccountRole.ROLE_USER,
                        null, organizationA.getId(), facilityA.getId())), 201);
        UUID facilityUserId = UUID.fromString(JsonPath.read(facilityResponse, "$.data.id"));

        mockMvc.perform(patch(ENDPOINT + "/" + orgUserId)
                        .header("Authorization", bearer(organizationAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Org User Updated\",\"phone\":\"0900000045\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullName").value("Org User Updated"));
        mockMvc.perform(patch(ENDPOINT + "/" + orgUserId + "/status")
                        .header("Authorization", bearer(organizationAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"INACTIVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("INACTIVE"));
        mockMvc.perform(post(ENDPOINT + "/" + orgUserId + "/reset-password")
                        .header("Authorization", bearer(organizationAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newPassword\":\"" + RESET_PASSWORD + "\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(patch(ENDPOINT + "/" + facilityUserId)
                        .header("Authorization", bearer(facilityAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Facility User Updated\",\"phone\":\"0900000046\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullName").value("Facility User Updated"));
        mockMvc.perform(patch(ENDPOINT + "/" + facilityUserId + "/status")
                        .header("Authorization", bearer(facilityAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"INACTIVE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("INACTIVE"));
        mockMvc.perform(post(ENDPOINT + "/" + facilityUserId + "/reset-password")
                        .header("Authorization", bearer(facilityAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newPassword\":\"" + RESET_PASSWORD + "\"}"))
                .andExpect(status().isOk());

        entityManager.flush();
        entityManager.clear();
        Account orgUser = accountRepository.findById(orgUserId).orElseThrow();
        Account facilityUser = accountRepository.findById(facilityUserId).orElseThrow();
        assertThat(orgUser.getOrganizationId()).isEqualTo(organizationA.getId());
        assertThat(orgUser.getFacilityId()).isNull();
        assertThat(orgUser.getFullName()).isEqualTo("Org User Updated");
        assertThat(orgUser.getStatus()).isEqualTo(AccountStatus.INACTIVE);
        assertThat(passwordEncoder.matches(RESET_PASSWORD, orgUser.getPasswordHash())).isTrue();
        assertThat(facilityUser.getOrganizationId()).isEqualTo(organizationA.getId());
        assertThat(facilityUser.getFacilityId()).isEqualTo(facilityA.getId());
        assertThat(facilityUser.getFullName()).isEqualTo("Facility User Updated");
        assertThat(facilityUser.getStatus()).isEqualTo(AccountStatus.INACTIVE);
        assertThat(passwordEncoder.matches(RESET_PASSWORD, facilityUser.getPasswordHash())).isTrue();

        long countBeforeDeniedRequests = accountRepository.count();
        mockMvc.perform(post(ENDPOINT)
                        .header("Authorization", bearer(organizationAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody("wrong-org-" + UUID.randomUUID() + "@example.test",
                                INITIAL_PASSWORD, "Wrong Org", AccountRole.ROLE_USER,
                                null, organizationB.getId(), null)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post(ENDPOINT)
                        .header("Authorization", bearer(facilityAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody("wrong-facility-" + UUID.randomUUID() + "@example.test",
                                INITIAL_PASSWORD, "Wrong Facility", AccountRole.ROLE_USER,
                                null, organizationB.getId(), facilityB.getId())))
                .andExpect(status().isForbidden());
        mockMvc.perform(post(ENDPOINT)
                        .header("Authorization", bearer(organizationAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody("scoped-admin-" + UUID.randomUUID() + "@example.test",
                                INITIAL_PASSWORD, "Scoped Admin", AccountRole.ROLE_ADMIN,
                                AdminScope.ORGANIZATION, organizationA.getId(), null)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post(ENDPOINT)
                        .header("Authorization", bearer(facilityAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody("facility-scoped-admin-" + UUID.randomUUID() + "@example.test",
                                INITIAL_PASSWORD, "Facility Scoped Admin", AccountRole.ROLE_ADMIN,
                                AdminScope.FACILITY, organizationA.getId(), facilityA.getId())))
                .andExpect(status().isForbidden());
        mockMvc.perform(post(ENDPOINT)
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody("mismatched-scope-" + UUID.randomUUID() + "@example.test",
                                INITIAL_PASSWORD, "Mismatched Scope", AccountRole.ROLE_ADMIN,
                                AdminScope.FACILITY, organizationA.getId(), facilityB.getId())))
                .andExpect(status().isBadRequest());
        entityManager.flush();
        entityManager.clear();
        assertThat(accountRepository.count()).isEqualTo(countBeforeDeniedRequests);
    }

    @Test
    void scopedAdminsCannotModifyOutOfScopeAccountsOrAssignRoles() throws Exception {
        String originalName = foreignUser.getFullName();
        String originalHash = foreignUser.getPasswordHash();
        Set<AccountRole> originalUserRoles = Set.copyOf(user.getRoles());
        AdminScope originalUserScope = user.getAdminScope();
        UUID originalUserOrganizationId = user.getOrganizationId();
        UUID originalUserFacilityId = user.getFacilityId();

        mockMvc.perform(patch(ENDPOINT + "/" + foreignUser.getId())
                        .header("Authorization", bearer(organizationAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Unauthorized Change\",\"phone\":null}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch(ENDPOINT + "/" + foreignUser.getId() + "/status")
                        .header("Authorization", bearer(facilityAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"INACTIVE\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post(ENDPOINT + "/" + foreignUser.getId() + "/reset-password")
                        .header("Authorization", bearer(organizationAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newPassword\":\"" + RESET_PASSWORD + "\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch(ENDPOINT + "/" + user.getId() + "/roles")
                        .header("Authorization", bearer(organizationAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roles\":[\"ROLE_ADMIN\"],\"adminScope\":\"SYSTEM\","
                                + "\"organizationId\":null,\"facilityId\":null}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(patch(ENDPOINT + "/" + user.getId() + "/roles")
                        .header("Authorization", bearer(facilityAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roles\":[\"ROLE_ADMIN\"],\"adminScope\":\"SYSTEM\","
                                + "\"organizationId\":null,\"facilityId\":null}"))
                .andExpect(status().isForbidden());

        entityManager.clear();
        Account unchanged = accountRepository.findById(foreignUser.getId()).orElseThrow();
        assertThat(unchanged.getFullName()).isEqualTo(originalName);
        assertThat(unchanged.getStatus()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(unchanged.getPasswordHash()).isEqualTo(originalHash);
        Account unchangedUser = accountRepository.findById(user.getId()).orElseThrow();
        assertThat(unchangedUser.getRoles()).isEqualTo(originalUserRoles);
        assertThat(unchangedUser.getAdminScope()).isEqualTo(originalUserScope);
        assertThat(unchangedUser.getOrganizationId()).isEqualTo(originalUserOrganizationId);
        assertThat(unchangedUser.getFacilityId()).isEqualTo(originalUserFacilityId);
    }

    @Test
    void profileUpdateCannotChangePersistedRolesOrAdministrativeScope() throws Exception {
        Set<AccountRole> originalRoles = Set.copyOf(user.getRoles());
        UUID originalOrganizationId = user.getOrganizationId();
        UUID originalFacilityId = user.getFacilityId();

        mockMvc.perform(patch(ENDPOINT + "/" + user.getId())
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Profile Only Update\",\"phone\":\"0900000099\","
                                + "\"roles\":[\"ROLE_ADMIN\"],\"adminScope\":\"SYSTEM\","
                                + "\"organizationId\":null,\"facilityId\":null}"))
                .andExpect(result -> assertThat(result.getResponse().getStatus())
                        .isIn(200, 400));

        entityManager.flush();
        entityManager.clear();
        Account reloaded = accountRepository.findById(user.getId()).orElseThrow();
        assertThat(reloaded.getRoles()).isEqualTo(originalRoles);
        assertThat(reloaded.getAdminScope()).isNull();
        assertThat(reloaded.getOrganizationId()).isEqualTo(originalOrganizationId);
        assertThat(reloaded.getFacilityId()).isEqualTo(originalFacilityId);
        if (reloaded.getFullName().equals("Profile Only Update")) {
            assertThat(reloaded.getRoles()).doesNotContain(AccountRole.ROLE_ADMIN);
        }
    }

    @Test
    void changingRolesAndScopeRevokesExistingAccessToken() throws Exception {
        long originalSessionVersion = user.getSessionVersion();
        String oldAccessToken = bearer(user);

        mockMvc.perform(patch(ENDPOINT + "/" + user.getId() + "/roles")
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roles\":[\"ROLE_ADMIN\"],\"adminScope\":\"SYSTEM\","
                                + "\"organizationId\":null,\"facilityId\":null}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.adminScope").value("SYSTEM"));

        entityManager.flush();
        entityManager.clear();
        Account promoted = accountRepository.findById(user.getId()).orElseThrow();
        assertThat(promoted.getRoles()).contains(AccountRole.ROLE_ADMIN);
        assertThat(promoted.getAdminScope()).isEqualTo(AdminScope.SYSTEM);
        assertThat(promoted.getSessionVersion()).isGreaterThan(originalSessionVersion);

        mockMvc.perform(get("/api/v1/admin/users")
                        .header("Authorization", oldAccessToken))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/admin/users")
                        .header("Authorization", bearer(promoted)))
                .andExpect(status().isOk());
    }

    @Test
    void userAndAnonymousCannotUseAdminWriteRoutesAndDeniedWritesDoNotPersist() throws Exception {
        long accountCount = accountRepository.count();
        String originalName = user.getFullName();

        for (MockHttpServletRequestBuilder request : validWriteRequests(user.getId())) {
            mockMvc.perform(request.header("Authorization", bearer(user)))
                    .andExpect(status().isForbidden());
        }
        for (MockHttpServletRequestBuilder request : validWriteRequests(user.getId())) {
            mockMvc.perform(request)
                    .andExpect(status().isUnauthorized());
        }

        entityManager.flush();
        entityManager.clear();
        assertThat(accountRepository.count()).isEqualTo(accountCount);
        Account unchanged = accountRepository.findById(user.getId()).orElseThrow();
        assertThat(unchanged.getFullName()).isEqualTo(originalName);
        assertThat(unchanged.getStatus()).isEqualTo(AccountStatus.ACTIVE);
    }

    @Test
    void invalidDuplicateAndMissingAccountRequestsReturnContractStatuses() throws Exception {
        long accountCount = accountRepository.count();
        mockMvc.perform(post(ENDPOINT)
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"not-an-email\",\"password\":\"" + INITIAL_PASSWORD
                                + "\",\"fullName\":\"Invalid\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errors").isNotEmpty());
        mockMvc.perform(post(ENDPOINT)
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody(user.getEmail(), INITIAL_PASSWORD, "Duplicate",
                                AccountRole.ROLE_USER, null, null, null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false));

        UUID missingId = UUID.randomUUID();
        mockMvc.perform(patch(ENDPOINT + "/" + missingId)
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Missing\",\"phone\":null}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch(ENDPOINT + "/" + missingId + "/status")
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ACTIVE\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch(ENDPOINT + "/" + missingId + "/roles")
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roles\":[\"ROLE_USER\"]}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(post(ENDPOINT + "/" + missingId + "/reset-password")
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newPassword\":\"" + RESET_PASSWORD + "\"}"))
                .andExpect(status().isNotFound());
        mockMvc.perform(patch(ENDPOINT + "/" + user.getId())
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\" \",\"phone\":null}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors").isNotEmpty());
        mockMvc.perform(patch(ENDPOINT + "/" + user.getId() + "/status")
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(patch(ENDPOINT + "/" + user.getId() + "/roles")
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roles\":[]}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(post(ENDPOINT + "/" + user.getId() + "/reset-password")
                        .header("Authorization", bearer(systemAdmin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newPassword\":\"short\"}"))
                .andExpect(status().isBadRequest());

        entityManager.flush();
        entityManager.clear();
        assertThat(accountRepository.count()).isEqualTo(accountCount);
        assertThat(accountRepository.findById(user.getId()).orElseThrow().getFullName())
                .isEqualTo("Test User");
    }

    private List<MockHttpServletRequestBuilder> validWriteRequests(UUID targetId) {
        return List.of(
                post(ENDPOINT)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createBody("denied-" + UUID.randomUUID() + "@example.test",
                                INITIAL_PASSWORD, "Denied", AccountRole.ROLE_USER,
                                null, organizationA.getId(), null)),
                patch(ENDPOINT + "/" + targetId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Denied\",\"phone\":null}"),
                patch(ENDPOINT + "/" + targetId + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"INACTIVE\"}"),
                patch(ENDPOINT + "/" + targetId + "/roles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roles\":[\"ROLE_USER\"]}"),
                post(ENDPOINT + "/" + targetId + "/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"newPassword\":\"" + RESET_PASSWORD + "\"}")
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

    private Account saveUser(String name, UUID organizationId, UUID facilityId) {
        Account account = new Account(name + "-" + UUID.randomUUID() + "@example.test",
                TEST_HASH, name.equals("in-scope-user") ? "Test User" : "Foreign User", null);
        account.setRoles(Set.of(AccountRole.ROLE_USER));
        account.setManagementScope(organizationId, facilityId);
        account.changeStatus(AccountStatus.ACTIVE);
        return accountRepository.saveAndFlush(account);
    }

    private String createBody(
            String email,
            String password,
            String fullName,
            AccountRole role,
            AdminScope scope,
            UUID organizationId,
            UUID facilityId
    ) {
        return "{\"email\":\"" + email + "\",\"password\":\"" + password
                + "\",\"fullName\":\"" + fullName + "\",\"role\":\"" + role
                + "\",\"adminScope\":" + (scope == null ? "null" : "\"" + scope + "\"")
                + ",\"organizationId\":" + (organizationId == null ? "null" : "\"" + organizationId + "\"")
                + ",\"facilityId\":" + (facilityId == null ? "null" : "\"" + facilityId + "\"") + "}";
    }

    private String loginBody(String email, String password) {
        return "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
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
