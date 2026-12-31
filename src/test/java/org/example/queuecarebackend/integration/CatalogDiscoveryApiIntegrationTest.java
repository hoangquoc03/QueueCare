package org.example.queuecarebackend.integration;

import org.example.queuecarebackend.common.persistence.RecordStatus;
import org.example.queuecarebackend.medicalservice.entity.MedicalService;
import org.example.queuecarebackend.medicalservice.repository.MedicalServiceRepository;
import org.example.queuecarebackend.specialty.entity.Specialty;
import org.example.queuecarebackend.specialty.repository.SpecialtyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@org.springframework.test.context.ContextConfiguration(
        initializers = org.example.queuecarebackend.testsupport.H2DatasourceIsolationGuard.class
)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK, properties = {
        "spring.datasource.url=jdbc:h2:mem:catalog-discovery-api;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "queuecare.jwt.secret=test-only-catalog-discovery-api-secret"
})
@AutoConfigureMockMvc
@Transactional
class CatalogDiscoveryApiIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SpecialtyRepository specialtyRepository;

    @Autowired
    private MedicalServiceRepository medicalServiceRepository;

    @BeforeEach
    void createCatalogFixtures() {
        specialtyRepository.saveAndFlush(new Specialty("CARD", "Heart Care", null));
        specialtyRepository.saveAndFlush(new Specialty("NEURO", "Neurology", null));
        Specialty inactiveSpecialty = new Specialty("OLD", "Heart Care Archive", null);
        inactiveSpecialty.changeStatus(RecordStatus.INACTIVE);
        specialtyRepository.saveAndFlush(inactiveSpecialty);

        medicalServiceRepository.saveAndFlush(
                new MedicalService("CONSULT", "General Service", null, 30, null)
        );
        medicalServiceRepository.saveAndFlush(
                new MedicalService("XRAY", "Radiology", null, 20, null)
        );
        MedicalService inactiveService = new MedicalService(
                "OLD-CONSULT", "General Consultation Archive", null, 30, null
        );
        inactiveService.changeStatus(RecordStatus.INACTIVE);
        medicalServiceRepository.saveAndFlush(inactiveService);
    }

    @Test
    void anonymousCanSearchActiveSpecialtiesByNameOrCode() throws Exception {
        mockMvc.perform(get("/api/v1/specialties").param("keyword", "card"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].code").value("CARD"))
                .andExpect(jsonPath("$.data.content[0].status").value("ACTIVE"));

        mockMvc.perform(get("/api/v1/specialties").param("keyword", "neurology"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].name").value("Neurology"));
    }

    @Test
    void anonymousCanSearchActiveMedicalServicesAndPaginate() throws Exception {
        mockMvc.perform(get("/api/v1/services")
                        .param("keyword", "consult")
                        .param("page", "0")
                        .param("size", "1")
                        .param("sort", "name,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.size").value(1))
                .andExpect(jsonPath("$.data.content[0].code").value("CONSULT"))
                .andExpect(jsonPath("$.data.content[0].status").value("ACTIVE"));

        mockMvc.perform(get("/api/v1/services").param("keyword", "general"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(1))
                .andExpect(jsonPath("$.data.content[0].name").value("General Service"));

        mockMvc.perform(get("/api/v1/services")
                        .param("page", "0")
                        .param("size", "1")
                        .param("sort", "name,asc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.totalPages").value(2))
                .andExpect(jsonPath("$.data.size").value(1));
    }

    @Test
    void catalogDiscoveryRejectsInvalidAndRepeatedKeywordValues() throws Exception {
        mockMvc.perform(get("/api/v1/specialties").param("keyword", "x".repeat(151)))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/services").param("keyword", "one", "two"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/services").param("size", "101"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void catalogAdminEndpointsRemainProtected() throws Exception {
        mockMvc.perform(get("/api/v1/admin/specialties"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/admin/services"))
                .andExpect(status().isUnauthorized());
    }
}
