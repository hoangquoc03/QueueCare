package org.example.queuecarebackend.integration;

import com.jayway.jsonpath.JsonPath;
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

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@org.springframework.test.context.ContextConfiguration(initializers = org.example.queuecarebackend.testsupport.H2DatasourceIsolationGuard.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK, properties = {
        "spring.datasource.url=jdbc:h2:mem:hospital-discovery-api;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "queuecare.jwt.secret=test-only-hospital-discovery-api-secret"
})
@AutoConfigureMockMvc
@Transactional
class HospitalDiscoveryApiIntegrationTest {
    private static final String SYSTEM_ADMIN = "system-admin";
    private static final String ORGANIZATION_ADMIN = "organization-admin";
    private static final String FACILITY_ADMIN = "facility-admin";
    private static final String USER = "user";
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
    private JwtService jwtService;

    @Autowired
    private EntityManager entityManager;

    private Organization activeOrganization;
    private Organization emptyOrganization;
    private Organization inactiveOrganization;
    private Facility activeFacility;
    private Facility emptyFacility;
    private Facility inactiveFacility;
    private Facility facilityUnderInactiveOrganization;
    private Department activeDepartment;
    private Department nullableDepartment;
    private Department inactiveDepartment;
    private Department departmentUnderInactiveFacility;
    private Department departmentUnderInactiveOrganization;
    private Map<String, String> tokens;

    @BeforeEach
    void createSyntheticHierarchyAndAccounts() {
        activeOrganization = organizationRepository.saveAndFlush(
                new Organization("Hospital Alpha", "alpha@example.test", "0900000001")
        );
        emptyOrganization = organizationRepository.saveAndFlush(
                new Organization("Hospital Empty", null, null)
        );
        inactiveOrganization = new Organization("Hospital Hidden", null, null);
        inactiveOrganization.changeStatus(RecordStatus.INACTIVE);
        inactiveOrganization = organizationRepository.saveAndFlush(inactiveOrganization);

        activeFacility = facilityRepository.saveAndFlush(new Facility(
                activeOrganization, "Clinic Alpha", "Main Street", "clinic@example.test", "0900000002"
        ));
        facilityRepository.saveAndFlush(new Facility(
                activeOrganization, "Clinic Beta", "West Road", null, null
        ));
        emptyFacility = facilityRepository.saveAndFlush(new Facility(
                activeOrganization, "Clinic Empty", "Empty Road", null, null
        ));
        inactiveFacility = new Facility(activeOrganization, "Clinic Hidden", "Hidden Road", null, null);
        inactiveFacility.changeStatus(RecordStatus.INACTIVE);
        inactiveFacility = facilityRepository.saveAndFlush(inactiveFacility);
        facilityUnderInactiveOrganization = facilityRepository.saveAndFlush(new Facility(
                inactiveOrganization, "Clinic Hidden Ancestor", "Hidden Road", null, null
        ));

        activeDepartment = departmentRepository.saveAndFlush(
                new Department(activeFacility, "Khoa Nội", "Mô tả khoa")
        );
        nullableDepartment = departmentRepository.saveAndFlush(
                new Department(activeFacility, "Khoa Ngoại", null)
        );
        inactiveDepartment = new Department(activeFacility, "Khoa Inactive", null);
        inactiveDepartment.changeStatus(RecordStatus.INACTIVE);
        inactiveDepartment = departmentRepository.saveAndFlush(inactiveDepartment);
        departmentUnderInactiveFacility = departmentRepository.saveAndFlush(
                new Department(inactiveFacility, "Khoa Hidden Facility", null)
        );
        departmentUnderInactiveOrganization = departmentRepository.saveAndFlush(
                new Department(facilityUnderInactiveOrganization, "Khoa Hidden Organization", null)
        );

        tokens = Map.of(
                USER, createToken(null),
                SYSTEM_ADMIN, createToken(AdminScope.SYSTEM),
                ORGANIZATION_ADMIN, createToken(AdminScope.ORGANIZATION),
                FACILITY_ADMIN, createToken(AdminScope.FACILITY)
        );
    }

    @Test
    void publicDiscoveryRoutesReturnIdenticalReadsForAnonymousAndAllAccountScopes() throws Exception {
        List<String> routes = List.of(
                "/api/v1/facilities",
                "/api/v1/facilities/" + activeFacility.getId(),
                "/api/v1/organizations/" + activeOrganization.getId() + "/facilities",
                "/api/v1/departments",
                "/api/v1/facilities/" + activeFacility.getId() + "/departments",
                "/api/v1/departments/" + activeDepartment.getId()
        );

        for (String route : routes) {
            String anonymousResponse = responseData(route, null);
            for (String token : tokens.values()) {
                assertThat(responseData(route, token)).isEqualTo(anonymousResponse);
            }
        }
    }

    @Test
    void collectionDefaultsAndSupportedSortsAreApplied() throws Exception {
        for (String route : collectionRoutes()) {
            mockMvc.perform(get(route))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.page").value(0))
                    .andExpect(jsonPath("$.data.size").value(20));
        }

        mockMvc.perform(get("/api/v1/facilities").param("sort", "name,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].name").value("Clinic Alpha"));
        mockMvc.perform(get("/api/v1/facilities").param("sort", "name,desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].name").value("Clinic Empty"));
    }

    @Test
    void filtersAreTrimmedAndBlankFiltersAreIgnored() throws Exception {
        mockMvc.perform(get("/api/v1/organizations")
                        .header("Authorization", "Bearer " + tokens.get(SYSTEM_ADMIN))
                        .param("keyword", " Hospital Alpha "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].id").value(activeOrganization.getId().toString()));

        mockMvc.perform(get("/api/v1/organizations")
                        .header("Authorization", "Bearer " + tokens.get(SYSTEM_ADMIN))
                        .param("keyword", " \t "))
                .andExpect(status().isOk())
                        .andExpect(jsonPath("$.data.totalElements").value(3));

        mockMvc.perform(get("/api/v1/facilities")
                        .param("keyword", " Clinic ")
                        .param("address", " Main "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].id").value(activeFacility.getId().toString()));

        mockMvc.perform(get("/api/v1/departments").param("keyword", " KHOA NỘI "))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].id").value(activeDepartment.getId().toString()));
    }

    @Test
    void invalidRawPagingAndSortValuesReturnBadRequest() throws Exception {
        for (String route : collectionRoutes()) {
            assertBadRequest(route, "page", "-1");
            assertBadRequest(route, "size", "0");
            assertBadRequest(route, "size", "-1");
            assertBadRequest(route, "size", "101");
            assertBadRequest(route, "page", "2147483648");
            assertBadRequest(route, "size", "2147483648");
            assertBadRequest(route, "sort", "id,asc");
            assertBadRequest(route, "sort", "name,sideways");
            assertBadRequest(route, "sort", "name,asc", "name,desc");
        }
    }

    @Test
    void overlengthFiltersReturnBadRequest() throws Exception {
        assertBadRequest("/api/v1/organizations", "keyword", "x".repeat(151));
        assertBadRequest("/api/v1/facilities", "keyword", "x".repeat(151));
        assertBadRequest("/api/v1/facilities", "address", "x".repeat(501));
        assertBadRequest("/api/v1/organizations/" + activeOrganization.getId() + "/facilities",
                "keyword", "x".repeat(151));
        assertBadRequest("/api/v1/organizations/" + activeOrganization.getId() + "/facilities",
                "address", "x".repeat(501));
        assertBadRequest("/api/v1/departments", "keyword", "x".repeat(151));
        assertBadRequest("/api/v1/facilities/" + activeFacility.getId() + "/departments",
                "keyword", "x".repeat(151));
    }

    @Test
    void sizeOneAndOneHundredAreAccepted() throws Exception {
        mockMvc.perform(get("/api/v1/organizations")
                        .header("Authorization", "Bearer " + tokens.get(SYSTEM_ADMIN))
                        .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.size").value(1))
                .andExpect(jsonPath("$.data.content.length()").value(1));
        mockMvc.perform(get("/api/v1/organizations")
                        .header("Authorization", "Bearer " + tokens.get(SYSTEM_ADMIN))
                        .param("size", "100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.size").value(100));
    }

    @Test
    void repeatedPageAndSizeValuesReturnBadRequestForEveryCollectionRoute() throws Exception {
        for (String route : collectionRoutes()) {
            assertBadRequest(route, "page", "0", "0");
            assertBadRequest(route, "size", "20", "20");
        }
    }

    @Test
    void duplicateApplicableFiltersReturnBadRequest() throws Exception {
        assertBadRequest("/api/v1/organizations", "keyword", "Hospital Alpha", "Hospital Empty");

        for (String route : List.of(
                "/api/v1/facilities",
                "/api/v1/organizations/" + activeOrganization.getId() + "/facilities"
        )) {
            assertBadRequest(route, "keyword", "Clinic Alpha", "Clinic Empty");
            assertBadRequest(route, "address", "Main Street", "Empty Road");
        }

        assertBadRequest("/api/v1/departments", "keyword", "Khoa Nội", "Khoa Ngoại");
        assertBadRequest(
                "/api/v1/facilities/" + activeFacility.getId() + "/departments",
                "keyword",
                "Khoa Nội",
                "Khoa Ngoại"
        );
    }

    @Test
    void unknownQueryParametersAreIgnoredForEveryCollectionRoute() throws Exception {
        for (String route : collectionRoutes()) {
            String expectedData = responseData(route, null);
            String body = successfulBody(get(route).param("unknownFilter", "ignored"));

            assertThat(JsonPath.read(body, "$.data").toString()).isEqualTo(expectedData);
        }
    }

    @Test
    void malformedPathIdsStillReturnBadRequest() throws Exception {
        mockMvc.perform(get("/api/v1/organizations/not-a-uuid")
                        .header("Authorization", "Bearer " + tokens.get(SYSTEM_ADMIN)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
        mockMvc.perform(get("/api/v1/organizations/" + UUID.randomUUID())
                        .header("Authorization", "Bearer " + tokens.get(SYSTEM_ADMIN)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/facilities/" + UUID.randomUUID()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/departments/" + UUID.randomUUID()))
                .andExpect(status().isNotFound());
    }

    @Test
    void nestedAndDetailRoutesEnforceFullActiveHierarchy() throws Exception {
        mockMvc.perform(get("/api/v1/organizations/" + inactiveOrganization.getId() + "/facilities"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/organizations/" + emptyOrganization.getId() + "/facilities"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").isEmpty());
        mockMvc.perform(get("/api/v1/organizations/" + UUID.randomUUID() + "/facilities"))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/facilities/" + inactiveFacility.getId() + "/departments"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/facilities/" + facilityUnderInactiveOrganization.getId()
                        + "/departments"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/facilities/" + emptyFacility.getId() + "/departments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content").isEmpty());
        mockMvc.perform(get("/api/v1/facilities/" + UUID.randomUUID() + "/departments"))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/v1/organizations/" + inactiveOrganization.getId())
                        .header("Authorization", "Bearer " + tokens.get(SYSTEM_ADMIN)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("INACTIVE"));
        mockMvc.perform(get("/api/v1/facilities/" + inactiveFacility.getId()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/facilities/" + facilityUnderInactiveOrganization.getId()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/departments/" + inactiveDepartment.getId()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/departments/" + departmentUnderInactiveFacility.getId()))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/departments/" + departmentUnderInactiveOrganization.getId()))
                .andExpect(status().isNotFound());
    }

    @Test
    void existingResponseFieldsRemainPresent() throws Exception {
        assertOrganizationResponse(
                JsonPath.read(successfulBody(get("/api/v1/organizations/" + activeOrganization.getId())
                        .header("Authorization", "Bearer " + tokens.get(SYSTEM_ADMIN))), "$.data"),
                activeOrganization
        );
        assertFacilityResponse(
                JsonPath.read(successfulBody(get("/api/v1/facilities/" + activeFacility.getId())), "$.data"),
                activeFacility
        );
        assertDepartmentResponse(
                JsonPath.read(successfulBody(get("/api/v1/departments/" + activeDepartment.getId())), "$.data"),
                activeDepartment
        );

        assertOrganizationResponse(
                JsonPath.read(
                        successfulBody(get("/api/v1/organizations")
                                .header("Authorization", "Bearer " + tokens.get(SYSTEM_ADMIN))
                                .param("keyword", "Hospital Alpha")),
                        "$.data.content[0]"
                ),
                activeOrganization
        );
        assertFacilityResponse(
                JsonPath.read(
                        successfulBody(get("/api/v1/facilities").param("keyword", "Clinic Alpha")),
                        "$.data.content[0]"
                ),
                activeFacility
        );
        assertDepartmentResponse(
                JsonPath.read(
                        successfulBody(get("/api/v1/departments").param("keyword", "Khoa Nội")),
                        "$.data.content[0]"
                ),
                activeDepartment
        );

        assertOrganizationResponse(
                JsonPath.read(successfulBody(get("/api/v1/organizations/" + emptyOrganization.getId())
                        .header("Authorization", "Bearer " + tokens.get(SYSTEM_ADMIN))), "$.data"),
                emptyOrganization
        );
        assertFacilityResponse(
                JsonPath.read(successfulBody(get("/api/v1/facilities/" + emptyFacility.getId())), "$.data"),
                emptyFacility
        );
        assertDepartmentResponse(
                JsonPath.read(
                        successfulBody(get("/api/v1/departments/" + nullableDepartment.getId())),
                        "$.data"
                ),
                nullableDepartment
        );
        assertDepartmentResponse(
                JsonPath.read(
                        successfulBody(get("/api/v1/departments").param("keyword", "Khoa Ngoại")),
                        "$.data.content[0]"
                ),
                nullableDepartment
        );
    }

    @Test
    void anonymousMasterDataWritesRemainDenied() throws Exception {
        long organizationsBefore = organizationRepository.count();
        long facilitiesBefore = facilityRepository.count();
        long departmentsBefore = departmentRepository.count();

        mockMvc.perform(post("/api/v1/organizations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Anonymous Organization\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/facilities")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":\"" + activeOrganization.getId()
                                + "\",\"name\":\"Anonymous Facility\",\"address\":\"Address\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/departments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"facilityId\":\"" + activeFacility.getId()
                                + "\",\"name\":\"Anonymous Department\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(put("/api/v1/organizations/" + activeOrganization.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Changed Organization\",\"email\":\"changed@example.test\","
                                + "\"phone\":\"0900000099\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/api/v1/organizations/" + activeOrganization.getId() + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"INACTIVE\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/v1/organizations/" + activeOrganization.getId()))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(put("/api/v1/facilities/" + activeFacility.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"organizationId\":\"" + activeOrganization.getId()
                                + "\",\"name\":\"Changed Facility\",\"address\":\"Changed Address\","
                                + "\"email\":\"changed@example.test\",\"phone\":\"0900000098\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/api/v1/facilities/" + activeFacility.getId() + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"INACTIVE\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/v1/facilities/" + activeFacility.getId()))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(put("/api/v1/departments/" + activeDepartment.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"facilityId\":\"" + activeFacility.getId()
                                + "\",\"name\":\"Changed Department\",\"description\":\"Changed description\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(patch("/api/v1/departments/" + activeDepartment.getId() + "/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"INACTIVE\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(delete("/api/v1/departments/" + activeDepartment.getId()))
                .andExpect(status().isUnauthorized());

        entityManager.flush();
        entityManager.clear();

        Organization unchangedOrganization = organizationRepository.findById(activeOrganization.getId())
                .orElseThrow();
        assertThat(unchangedOrganization.getName()).isEqualTo("Hospital Alpha");
        assertThat(unchangedOrganization.getEmail()).isEqualTo("alpha@example.test");
        assertThat(unchangedOrganization.getPhone()).isEqualTo("0900000001");
        assertThat(unchangedOrganization.getStatus()).isEqualTo(RecordStatus.ACTIVE);

        Facility unchangedFacility = facilityRepository.findById(activeFacility.getId()).orElseThrow();
        assertThat(unchangedFacility.getOrganization().getId()).isEqualTo(activeOrganization.getId());
        assertThat(unchangedFacility.getName()).isEqualTo("Clinic Alpha");
        assertThat(unchangedFacility.getAddress()).isEqualTo("Main Street");
        assertThat(unchangedFacility.getEmail()).isEqualTo("clinic@example.test");
        assertThat(unchangedFacility.getPhone()).isEqualTo("0900000002");
        assertThat(unchangedFacility.getStatus()).isEqualTo(RecordStatus.ACTIVE);

        Department unchangedDepartment = departmentRepository.findById(activeDepartment.getId()).orElseThrow();
        assertThat(unchangedDepartment.getFacility().getId()).isEqualTo(activeFacility.getId());
        assertThat(unchangedDepartment.getName()).isEqualTo("Khoa Nội");
        assertThat(unchangedDepartment.getDescription()).isEqualTo("Mô tả khoa");
        assertThat(unchangedDepartment.getStatus()).isEqualTo(RecordStatus.ACTIVE);
        assertThat(organizationRepository.count()).isEqualTo(organizationsBefore);
        assertThat(facilityRepository.count()).isEqualTo(facilitiesBefore);
        assertThat(departmentRepository.count()).isEqualTo(departmentsBefore);
    }

    private List<String> collectionRoutes() {
        return List.of(
                "/api/v1/facilities",
                "/api/v1/organizations/" + activeOrganization.getId() + "/facilities",
                "/api/v1/departments",
                "/api/v1/facilities/" + activeFacility.getId() + "/departments"
        );
    }

    private String responseData(String route, String token) throws Exception {
        MockHttpServletRequestBuilder request = get(route);
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        String body = successfulBody(request);
        return JsonPath.read(body, "$.data").toString();
    }

    private String successfulBody(MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request)
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    private void assertBadRequest(String route, String parameter, String... values) throws Exception {
        MockHttpServletRequestBuilder request = get(route).param(parameter, values);
        if (route.equals("/api/v1/organizations")) {
            request.header("Authorization", "Bearer " + tokens.get(SYSTEM_ADMIN));
        }
        mockMvc.perform(request)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Dữ liệu gửi lên không hợp lệ"))
                .andExpect(jsonPath("$.data").value(nullValue()))
                .andExpect(jsonPath("$.errors[0].field").value("query"));
    }

    private void assertOrganizationResponse(Object data, Organization expected) {
        Map<?, ?> response = assertResponseFields(
                data, "id", "name", "email", "phone", "status", "createdAt", "updatedAt"
        );
        assertJsonString(response, "id", expected.getId().toString());
        assertJsonString(response, "name", expected.getName());
        assertNullableJsonString(response, "email", expected.getEmail());
        assertNullableJsonString(response, "phone", expected.getPhone());
        assertJsonString(response, "status", expected.getStatus().name());
        assertJsonTimestamp(response, "createdAt");
        assertJsonTimestamp(response, "updatedAt");
    }

    private void assertFacilityResponse(Object data, Facility expected) {
        Map<?, ?> response = assertResponseFields(
                data, "id", "organizationId", "name", "address", "email", "phone",
                "status", "createdAt", "updatedAt"
        );
        assertJsonString(response, "id", expected.getId().toString());
        assertJsonString(response, "organizationId", expected.getOrganization().getId().toString());
        assertJsonString(response, "name", expected.getName());
        assertJsonString(response, "address", expected.getAddress());
        assertNullableJsonString(response, "email", expected.getEmail());
        assertNullableJsonString(response, "phone", expected.getPhone());
        assertJsonString(response, "status", expected.getStatus().name());
        assertJsonTimestamp(response, "createdAt");
        assertJsonTimestamp(response, "updatedAt");
    }

    private void assertDepartmentResponse(Object data, Department expected) {
        Map<?, ?> response = assertResponseFields(
                data, "id", "facilityId", "name", "description", "status", "createdAt", "updatedAt"
        );
        assertJsonString(response, "id", expected.getId().toString());
        assertJsonString(response, "facilityId", expected.getFacility().getId().toString());
        assertJsonString(response, "name", expected.getName());
        assertNullableJsonString(response, "description", expected.getDescription());
        assertJsonString(response, "status", expected.getStatus().name());
        assertJsonTimestamp(response, "createdAt");
        assertJsonTimestamp(response, "updatedAt");
    }

    private Map<?, ?> assertResponseFields(Object data, String... fields) {
        assertThat(data).isInstanceOf(Map.class);
        Map<?, ?> response = (Map<?, ?>) data;
        assertThat(responseFieldNames(response)).containsExactlyInAnyOrder(fields);
        return response;
    }

    private void assertJsonString(Map<?, ?> response, String field, String expected) {
        assertThat(response.get(field)).isInstanceOf(String.class).isEqualTo(expected);
    }

    private void assertNullableJsonString(Map<?, ?> response, String field, String expected) {
        assertThat(responseFieldNames(response)).contains(field);
        if (expected == null) {
            assertThat(response.get(field)).isNull();
        } else {
            assertJsonString(response, field, expected);
        }
    }

    private void assertJsonTimestamp(Map<?, ?> response, String field) {
        assertThat(response.get(field)).isInstanceOf(String.class);
        Instant.parse((String) response.get(field));
    }

    private List<String> responseFieldNames(Map<?, ?> response) {
        return response.keySet().stream().map(String::valueOf).toList();
    }

    private String createToken(AdminScope scope) {
        Account account = new Account(
                "discovery-" + UUID.randomUUID() + "@example.test",
                "test-only-hash",
                "Discovery Test",
                null
        );
        account.changeStatus(AccountStatus.ACTIVE);
        account.setRoles(Set.of(AccountRole.ROLE_USER));
        if (scope == AdminScope.SYSTEM) {
            account.assignAdminScope(AdminScope.SYSTEM, null, null);
        } else if (scope == AdminScope.ORGANIZATION) {
            account.assignAdminScope(AdminScope.ORGANIZATION, activeOrganization.getId(), null);
        } else if (scope == AdminScope.FACILITY) {
            account.assignAdminScope(AdminScope.FACILITY, activeOrganization.getId(), activeFacility.getId());
        }
        account = accountRepository.saveAndFlush(account);
        return jwtService.generateAccessToken(account);
    }
}
