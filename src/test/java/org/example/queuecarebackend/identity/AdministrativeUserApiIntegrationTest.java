package org.example.queuecarebackend.identity;

import com.jayway.jsonpath.JsonPath;
import jakarta.persistence.EntityManager;
import org.example.queuecarebackend.identity.entity.Account;
import org.example.queuecarebackend.identity.entity.AccountRole;
import org.example.queuecarebackend.identity.entity.AccountStatus;
import org.example.queuecarebackend.identity.entity.AdminScope;
import org.example.queuecarebackend.identity.repository.AccountRepository;
import org.example.queuecarebackend.identity.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@org.springframework.test.context.ContextConfiguration(initializers = org.example.queuecarebackend.testsupport.H2DatasourceIsolationGuard.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK, properties = {
        "spring.datasource.url=jdbc:h2:mem:admin-user-api;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "queuecare.jwt.secret=test-only-administrative-user-api-secret"
})
@AutoConfigureMockMvc
@Transactional
class AdministrativeUserApiIntegrationTest {
    private static final String ENDPOINT = "/api/v1/admin/users";
    private static final String TEST_HASH = "test-only-hash";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private EntityManager entityManager;

    @Autowired
    private JwtService jwtService;

    private UUID organizationId;
    private UUID otherOrganizationId;
    private UUID facilityId;
    private UUID otherFacilityId;
    private Account systemAdmin;
    private Account organizationAdmin;
    private Account facilityAdmin;
    private Account user;
    private Account systemAdminWithLegacyScope;
    private List<Account> allAccounts;

    @BeforeEach
    void createSyntheticAccounts() {
        organizationId = UUID.randomUUID();
        otherOrganizationId = UUID.randomUUID();
        facilityId = UUID.randomUUID();
        otherFacilityId = UUID.randomUUID();
        allAccounts = new ArrayList<>();

        systemAdmin = saveAdmin("system-admin", AdminScope.SYSTEM, null, null);
        organizationAdmin = saveAdmin("organization-admin", AdminScope.ORGANIZATION, organizationId, null);
        facilityAdmin = saveAdmin("facility-admin", AdminScope.FACILITY, organizationId, facilityId);
        user = saveUser("user", organizationId, facilityId);

        saveUser("organization-user-a", organizationId, facilityId);
        saveUser("organization-user-b", organizationId, otherFacilityId);
        saveAdmin("organization-admin-peer", AdminScope.ORGANIZATION, organizationId, null);
        saveUser("other-organization-user", otherOrganizationId, facilityId);
        saveUser("other-facility-user", organizationId, otherFacilityId);
        saveAdmin("facility-admin-peer", AdminScope.FACILITY, organizationId, facilityId);

        systemAdminWithLegacyScope = saveAdmin("system-admin-legacy-scope", AdminScope.SYSTEM, null, null);
        systemAdminWithLegacyScope.setManagementScope(organizationId, facilityId);
        accountRepository.saveAndFlush(systemAdminWithLegacyScope);
    }

    @Test
    void anonymousAndUserAreDeniedByTheSecurityFilterChain() throws Exception {
        mockMvc.perform(get(ENDPOINT))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get(ENDPOINT).header("Authorization", bearer(user)))
                .andExpect(status().isForbidden());
    }

    @Test
    void persistedAccountRolesOverrideRolesClaimedByJwt() throws Exception {
        user.setRoles(Set.of(AccountRole.ROLE_ADMIN));
        String tokenWithElevatedClaim = jwtService.generateAccessToken(user);
        user.setRoles(Set.of(AccountRole.ROLE_USER));
        accountRepository.saveAndFlush(user);
        entityManager.clear();

        assertThat(accountRepository.findById(user.getId()).orElseThrow().getRoles())
                .containsExactly(AccountRole.ROLE_USER);
        mockMvc.perform(get(ENDPOINT)
                        .header("Authorization", "Bearer " + tokenWithElevatedClaim))
                .andExpect(status().isForbidden());
    }

    @Test
    void systemAdminGetsAllAccountsWithDefaultPagination() throws Exception {
        String body = successfulBody(get(ENDPOINT).header("Authorization", bearer(systemAdmin)));

        assertThat((Integer) JsonPath.read(body, "$.data.page")).isZero();
        assertThat((Integer) JsonPath.read(body, "$.data.size")).isEqualTo(20);
        assertThat((Integer) JsonPath.read(body, "$.data.totalElements")).isEqualTo(allAccounts.size());
        String explicitDefaultSort = successfulBody(get(ENDPOINT)
                .header("Authorization", bearer(systemAdmin))
                .param("sort", "createdAt,asc"));
        assertThat(ids(body)).containsExactlyElementsOf(ids(explicitDefaultSort));
        assertThat(ids(body)).containsExactlyInAnyOrderElementsOf(allAccounts.stream()
                .map(account -> account.getId().toString())
                .toList());
    }

    @Test
    void organizationAdminOnlyGetsAccountsInThePrincipalOrganization() throws Exception {
        String body = successfulBody(get(ENDPOINT).header("Authorization", bearer(organizationAdmin)));

        assertThat(ids(body)).containsExactlyInAnyOrderElementsOf(allAccounts.stream()
                .filter(account -> organizationId.equals(account.getOrganizationId()))
                .filter(account -> !isSystemAdmin(account))
                .map(account -> account.getId().toString())
                .toList());
        assertThat(ids(body)).doesNotContain(systemAdminWithLegacyScope.getId().toString());
    }

    @Test
    void facilityAdminOnlyGetsAccountsInThePrincipalFacility() throws Exception {
        String body = successfulBody(get(ENDPOINT).header("Authorization", bearer(facilityAdmin)));

        assertThat(ids(body)).containsExactlyInAnyOrderElementsOf(allAccounts.stream()
                .filter(account -> facilityId.equals(account.getFacilityId()))
                .filter(account -> !isSystemAdmin(account))
                .map(account -> account.getId().toString())
                .toList());
        assertThat(ids(body)).doesNotContain(systemAdminWithLegacyScope.getId().toString());
    }

    @Test
    void detailAndListingEnforceTheSameScopedAdminBoundaries() throws Exception {
        mockMvc.perform(get(ENDPOINT + "/" + user.getId())
                        .header("Authorization", bearer(organizationAdmin)))
                .andExpect(status().isOk());
        mockMvc.perform(get(ENDPOINT + "/" + user.getId())
                        .header("Authorization", bearer(facilityAdmin)))
                .andExpect(status().isOk());

        Account outsideOrganization = allAccounts.stream()
                .filter(account -> otherOrganizationId.equals(account.getOrganizationId()))
                .findFirst()
                .orElseThrow();
        Account outsideFacility = allAccounts.stream()
                .filter(account -> otherFacilityId.equals(account.getFacilityId()))
                .findFirst()
                .orElseThrow();
        mockMvc.perform(get(ENDPOINT + "/" + outsideOrganization.getId())
                        .header("Authorization", bearer(organizationAdmin)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(ENDPOINT + "/" + outsideFacility.getId())
                        .header("Authorization", bearer(facilityAdmin)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(ENDPOINT + "/" + systemAdminWithLegacyScope.getId())
                        .header("Authorization", bearer(organizationAdmin)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get(ENDPOINT + "/" + systemAdminWithLegacyScope.getId())
                        .header("Authorization", bearer(facilityAdmin)))
                .andExpect(status().isForbidden());
    }

    @Test
    void clientSuppliedScopeParametersCannotExpandThePrincipalScope() throws Exception {
        String scopedResponse = successfulBody(get(ENDPOINT)
                .header("Authorization", bearer(organizationAdmin)));
        String requestWithForeignScope = successfulBody(get(ENDPOINT)
                .header("Authorization", bearer(organizationAdmin))
                .param("organizationId", otherOrganizationId.toString())
                .param("facilityId", otherFacilityId.toString()));

        assertThat(ids(requestWithForeignScope)).containsExactlyElementsOf(ids(scopedResponse));
    }

    @Test
    void customPagesHaveNoDuplicateRecordsAndPreserveDatabaseSortOrder() throws Exception {
        List<String> expected = allAccounts.stream()
                .map(account -> account.getEmail())
                .sorted()
                .toList();
        List<String> pagedIds = new ArrayList<>();
        for (int page = 0; page < (expected.size() + 1) / 2; page++) {
            String body = successfulBody(get(ENDPOINT)
                    .header("Authorization", bearer(systemAdmin))
                    .param("page", Integer.toString(page))
                    .param("size", "2")
                    .param("sort", "email,asc"));
            pagedIds.addAll(ids(body));
        }

        List<String> expectedIds = allAccounts.stream()
                .sorted((left, right) -> left.getEmail().compareTo(right.getEmail()))
                .map(account -> account.getId().toString())
                .toList();
        assertThat(pagedIds).containsExactlyElementsOf(expectedIds).doesNotHaveDuplicates();
    }

    @Test
    void customSortsAreAppliedAndIdProvidesStableTieBreaking() throws Exception {
        String descendingBody = successfulBody(get(ENDPOINT)
                .header("Authorization", bearer(systemAdmin))
                .param("sort", "email,desc"));
        assertThat(emails(descendingBody)).containsExactlyElementsOf(allAccounts.stream()
                .map(Account::getEmail)
                .sorted((left, right) -> right.compareTo(left))
                .toList());

        String idSortedBody = successfulBody(get(ENDPOINT)
                .header("Authorization", bearer(systemAdmin))
                .param("sort", "id,asc"));
        String tiedSortBody = successfulBody(get(ENDPOINT)
                .header("Authorization", bearer(systemAdmin))
                .param("sort", "status,asc"));
        assertThat(ids(tiedSortBody)).containsExactlyElementsOf(ids(idSortedBody));

        String multiSortBody = successfulBody(get(ENDPOINT)
                .header("Authorization", bearer(systemAdmin))
                .param("sort", "status,asc", "email,desc"));
        assertThat(emails(multiSortBody)).containsExactlyElementsOf(allAccounts.stream()
                .map(Account::getEmail)
                .sorted((left, right) -> right.compareTo(left))
                .toList());
    }

    @Test
    void pageAndSizeBoundariesAreAccepted() throws Exception {
        mockMvc.perform(get(ENDPOINT)
                        .header("Authorization", bearer(systemAdmin))
                        .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.size").value(1))
                .andExpect(jsonPath("$.data.content.length()").value(1));

        mockMvc.perform(get(ENDPOINT)
                        .header("Authorization", bearer(systemAdmin))
                        .param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.size").value(100));

        mockMvc.perform(get(ENDPOINT)
                        .header("Authorization", bearer(systemAdmin))
                        .param("page", "100")
                        .param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").isEmpty());
    }

    @Test
    void invalidPaginationAndDuplicateScalarParametersReturnBadRequest() throws Exception {
        assertBadRequest(get(ENDPOINT).header("Authorization", bearer(systemAdmin)).param("page", "-1"));
        assertBadRequest(get(ENDPOINT).header("Authorization", bearer(systemAdmin)).param("page", "wrong"));
        assertBadRequest(get(ENDPOINT).header("Authorization", bearer(systemAdmin))
                .param("page", "2147483648"));
        assertBadRequest(get(ENDPOINT).header("Authorization", bearer(systemAdmin)).param("size", "0"));
        assertBadRequest(get(ENDPOINT).header("Authorization", bearer(systemAdmin)).param("size", "101"));
        assertBadRequest(get(ENDPOINT).header("Authorization", bearer(systemAdmin)).param("size", "-1"));
        assertBadRequest(get(ENDPOINT).header("Authorization", bearer(systemAdmin))
                .param("size", "2147483648"));
        assertBadRequest(get(ENDPOINT).header("Authorization", bearer(systemAdmin))
                .param("page", "0", "0"));
        assertBadRequest(get(ENDPOINT).header("Authorization", bearer(systemAdmin))
                .param("size", "20", "20"));
        assertBadRequest(get(ENDPOINT).header("Authorization", bearer(systemAdmin))
                .param("page", "2147483647")
                .param("size", "100"));
    }

    @Test
    void sortFieldsAndDirectionsAreValidatedAndRepeatedSortFieldsAreRejected() throws Exception {
        String supportedSort = successfulBody(get(ENDPOINT)
                .header("Authorization", bearer(systemAdmin))
                .param("sort", "fullName"));
        assertThat(emails(supportedSort)).hasSize(allAccounts.size());

        assertBadRequest(get(ENDPOINT).header("Authorization", bearer(systemAdmin))
                .param("sort", "unknownField,asc"));
        assertBadRequest(get(ENDPOINT).header("Authorization", bearer(systemAdmin))
                .param("sort", "passwordHash,asc"));
        assertBadRequest(get(ENDPOINT).header("Authorization", bearer(systemAdmin))
                .param("sort", "roles,asc"));
        assertBadRequest(get(ENDPOINT).header("Authorization", bearer(systemAdmin))
                .param("sort", "email,sideways"));
        assertBadRequest(get(ENDPOINT).header("Authorization", bearer(systemAdmin))
                .param("sort", "email,asc", "email,desc"));
    }

    @Test
    void emptyRepositoryScopeProducesAnEmptyPage() {
        var page = accountRepository.findAccountIdsByOrganizationScope(
                UUID.randomUUID(),
                AdminScope.SYSTEM,
                AccountRole.ROLE_ADMIN,
                PageRequest.of(0, 20)
        );

        assertThat(page.getContent()).isEmpty();
        assertThat(page.getTotalElements()).isZero();
    }

    private Account saveUser(String name, UUID accountOrganizationId, UUID accountFacilityId) {
        Account account = new Account(name + "@example.test", TEST_HASH, name, null);
        account.setRoles(Set.of(AccountRole.ROLE_USER));
        account.changeStatus(AccountStatus.ACTIVE);
        account.setManagementScope(accountOrganizationId, accountFacilityId);
        return save(account);
    }

    private Account saveAdmin(
            String name,
            AdminScope scope,
            UUID accountOrganizationId,
            UUID accountFacilityId
    ) {
        Account account = new Account(name + "@example.test", TEST_HASH, name, null);
        account.setRoles(Set.of(AccountRole.ROLE_ADMIN));
        account.changeStatus(AccountStatus.ACTIVE);
        account.assignAdminScope(scope, accountOrganizationId, accountFacilityId);
        return save(account);
    }

    private Account save(Account account) {
        Account saved = accountRepository.saveAndFlush(account);
        allAccounts.add(saved);
        return saved;
    }

    private boolean isSystemAdmin(Account account) {
        return account.getAdminScope() == AdminScope.SYSTEM
                && account.getRoles().contains(AccountRole.ROLE_ADMIN);
    }

    private String bearer(Account account) {
        return "Bearer " + jwtService.generateAccessToken(account);
    }

    private String successfulBody(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request)
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    private void assertBadRequest(MockHttpServletRequestBuilder request) throws Exception {
        mockMvc.perform(request)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    private List<String> ids(String body) {
        List<?> values = JsonPath.read(body, "$.data.content[*].id");
        return values.stream().map(Object::toString).toList();
    }

    private List<String> emails(String body) {
        List<?> values = JsonPath.read(body, "$.data.content[*].email");
        return values.stream().map(Object::toString).toList();
    }
}
