package org.example.queuecarebackend.organization;

import org.example.queuecarebackend.facility.entity.Facility;
import org.example.queuecarebackend.facility.repository.FacilityRepository;
import org.example.queuecarebackend.common.persistence.RecordStatus;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@org.springframework.test.context.ContextConfiguration(
        initializers = org.example.queuecarebackend.testsupport.H2DatasourceIsolationGuard.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK, properties = {
        "spring.datasource.url=jdbc:h2:mem:organization-admin-scope-api;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "queuecare.jwt.secret=test-only-organization-admin-scope-api-secret"
})
@AutoConfigureMockMvc
@Transactional
class OrganizationAdminScopeApiIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private FacilityRepository facilityRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private JwtService jwtService;

    private Organization organizationA;
    private Organization organizationB;
    private Facility facilityA;
    private Facility facilityB;
    private String systemAdminToken;
    private String organizationAdminToken;
    private String otherOrganizationAdminToken;
    private String facilityAdminToken;
    private String userToken;
    private String doctorToken;
    private String inactiveAdminToken;
    private String adminWithoutScopeToken;
    private String organizationAdminWithoutOrganizationToken;
    private String facilityAdminWithMismatchToken;
    private String facilityAdminWithMissingFacilityToken;

    @BeforeEach
    void createOrganizationsFacilitiesAndAccounts() {
        organizationA = organizationRepository.saveAndFlush(
                new Organization("Scope Organization A", null, null));
        organizationB = new Organization("Scope Organization B", null, null);
        organizationB.changeStatus(RecordStatus.INACTIVE);
        organizationB = organizationRepository.saveAndFlush(organizationB);
        facilityA = facilityRepository.saveAndFlush(
                new Facility(organizationA, "Scope Facility A", "Address A", null, null));
        facilityB = facilityRepository.saveAndFlush(
                new Facility(organizationB, "Scope Facility B", "Address B", null, null));

        systemAdminToken = token(createAccount(
                AccountRole.ROLE_ADMIN, AdminScope.SYSTEM, null, null, AccountStatus.ACTIVE));
        organizationAdminToken = token(createAccount(
                AccountRole.ROLE_ADMIN, AdminScope.ORGANIZATION,
                organizationA.getId(), null, AccountStatus.ACTIVE));
        otherOrganizationAdminToken = token(createAccount(
                AccountRole.ROLE_ADMIN, AdminScope.ORGANIZATION,
                organizationB.getId(), null, AccountStatus.ACTIVE));
        facilityAdminToken = token(createAccount(
                AccountRole.ROLE_ADMIN, AdminScope.FACILITY,
                organizationA.getId(), facilityA.getId(), AccountStatus.ACTIVE));
        userToken = token(createAccount(
                AccountRole.ROLE_USER, null, null, null, AccountStatus.ACTIVE));
        doctorToken = token(createAccount(
                AccountRole.ROLE_DOCTOR, null, null, null, AccountStatus.ACTIVE));
        inactiveAdminToken = token(createAccount(
                AccountRole.ROLE_ADMIN, AdminScope.SYSTEM, null, null, AccountStatus.INACTIVE));
        adminWithoutScopeToken = token(createAccount(
                AccountRole.ROLE_ADMIN, null, null, null, AccountStatus.ACTIVE));
        Account organizationAdminWithoutOrganization = createAccount(
                AccountRole.ROLE_ADMIN, AdminScope.ORGANIZATION,
                organizationA.getId(), null, AccountStatus.ACTIVE);
        organizationAdminWithoutOrganization.setManagementScope(null, null);
        organizationAdminWithoutOrganizationToken = token(
                accountRepository.saveAndFlush(organizationAdminWithoutOrganization));
        facilityAdminWithMismatchToken = token(createAccount(
                AccountRole.ROLE_ADMIN, AdminScope.FACILITY,
                organizationA.getId(), facilityB.getId(), AccountStatus.ACTIVE));
        facilityAdminWithMissingFacilityToken = token(createAccount(
                AccountRole.ROLE_ADMIN, AdminScope.FACILITY,
                organizationA.getId(), UUID.randomUUID(), AccountStatus.ACTIVE));
    }

    @Test
    void systemAdminCanListAndReadEveryOrganization() throws Exception {
        mockMvc.perform(adminGet("/api/v1/organizations", systemAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(2));

        mockMvc.perform(adminGet("/api/v1/organizations/{id}", systemAdminToken, organizationB.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(organizationB.getId().toString()))
                .andExpect(jsonPath("$.data.status").value("INACTIVE"));
    }

    @Test
    void organizationAdminIsLimitedToAssignedOrganizationEvenWithClientScopeParameters() throws Exception {
        mockMvc.perform(adminGet("/api/v1/organizations", organizationAdminToken)
                        .param("organizationId", organizationB.getId().toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":\"" + organizationB.getId() + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].id").value(organizationA.getId().toString()));

        mockMvc.perform(adminGet(
                        "/api/v1/organizations/{id}",
                        organizationAdminToken,
                        organizationA.getId())
                        .param("organizationId", organizationB.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(organizationA.getId().toString()));

        mockMvc.perform(adminGet("/api/v1/organizations/{id}", organizationAdminToken, organizationB.getId()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.data").value(org.hamcrest.Matchers.nullValue()));

        mockMvc.perform(adminGet(
                        "/api/v1/organizations/{id}",
                        organizationAdminToken,
                        organizationB.getId())
                        .param("organizationId", organizationA.getId().toString()))
                .andExpect(status().isForbidden());

        mockMvc.perform(adminGet(
                        "/api/v1/organizations/{id}",
                        organizationAdminToken,
                        organizationB.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":\"" + organizationA.getId() + "\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(adminGet(
                        "/api/v1/organizations/{id}",
                        organizationAdminToken,
                        organizationA.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":\"" + organizationB.getId() + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(organizationA.getId().toString()));

        mockMvc.perform(adminGet("/api/v1/organizations", otherOrganizationAdminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].id").value(organizationB.getId().toString()));
        mockMvc.perform(adminGet(
                        "/api/v1/organizations/{id}",
                        otherOrganizationAdminToken,
                        organizationB.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("INACTIVE"));
    }

    @Test
    void facilityAdminCannotListOrganizationsAndCanReadOnlyVerifiedParent() throws Exception {
        mockMvc.perform(adminGet("/api/v1/organizations", facilityAdminToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(adminGet("/api/v1/organizations/{id}", facilityAdminToken, organizationA.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(organizationA.getId().toString()));

        mockMvc.perform(adminGet("/api/v1/organizations/{id}", facilityAdminToken, organizationB.getId()))
                .andExpect(status().isForbidden());

        mockMvc.perform(adminGet("/api/v1/organizations", facilityAdminWithMismatchToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(adminGet(
                        "/api/v1/organizations/{id}",
                        facilityAdminWithMismatchToken,
                        organizationA.getId()))
                .andExpect(status().isForbidden());

        mockMvc.perform(adminGet("/api/v1/organizations", facilityAdminWithMissingFacilityToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(adminGet(
                        "/api/v1/organizations/{id}",
                        facilityAdminWithMissingFacilityToken,
                        organizationA.getId()))
                .andExpect(status().isForbidden());
    }

    @Test
    void onlyActiveAdminsWithValidScopeCanCallOrganizationAdminGets() throws Exception {
        for (String token : Set.of(userToken, doctorToken, inactiveAdminToken)) {
            assertDenied(token, "/api/v1/organizations");
            assertDenied(token, "/api/v1/organizations/" + organizationA.getId());
        }

        assertDenied(adminWithoutScopeToken, "/api/v1/organizations");
        assertDenied(adminWithoutScopeToken, "/api/v1/organizations/" + organizationA.getId());
        assertDenied(organizationAdminWithoutOrganizationToken, "/api/v1/organizations");
        assertDenied(
                organizationAdminWithoutOrganizationToken,
                "/api/v1/organizations/" + organizationA.getId());

        mockMvc.perform(get("/api/v1/organizations"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/organizations/{id}", organizationA.getId()))
                .andExpect(status().isUnauthorized());
    }

    private Account createAccount(
            AccountRole role,
            AdminScope scope,
            UUID organizationId,
            UUID facilityId,
            AccountStatus status) {
        Account account = new Account(
                UUID.randomUUID() + "@organization-scope.test",
                "test-only-hash",
                "Organization Scope Test",
                null);
        account.changeStatus(status);
        account.setRoles(Set.of(role));
        if (scope != null) {
            account.assignAdminScope(scope, organizationId, facilityId);
        }
        return accountRepository.saveAndFlush(account);
    }

    private String token(Account account) {
        return jwtService.generateAccessToken(account);
    }

    private MockHttpServletRequestBuilder adminGet(String path, String token, Object... uriVariables) {
        return get(path, uriVariables).header("Authorization", "Bearer " + token);
    }

    private void assertDenied(String token, String path) throws Exception {
        mockMvc.perform(get(path).header("Authorization", "Bearer " + token))
                .andExpect(status().is4xxClientError())
                .andExpect(jsonPath("$.success").value(false));
    }
}
