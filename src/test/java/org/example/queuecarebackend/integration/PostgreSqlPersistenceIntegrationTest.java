package org.example.queuecarebackend.integration;

import org.example.queuecarebackend.department.entity.Department;
import org.example.queuecarebackend.department.repository.DepartmentRepository;
import org.example.queuecarebackend.facility.entity.Facility;
import org.example.queuecarebackend.facility.repository.FacilityRepository;
import org.example.queuecarebackend.organization.entity.Organization;
import org.example.queuecarebackend.organization.repository.OrganizationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Transactional
@EnabledIfEnvironmentVariable(named = "DB_URL", matches = "jdbc:postgresql:.+")
class PostgreSqlPersistenceIntegrationTest {
    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private FacilityRepository facilityRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Test
    void persistsOrganizationFacilityAndDepartmentRelations() {
        Organization organization = organizationRepository.saveAndFlush(
                new Organization("Tổ chức kiểm thử", null, null)
        );
        Facility facility = facilityRepository.saveAndFlush(
                new Facility(organization, "Cơ sở kiểm thử", "Địa chỉ kiểm thử", null, null)
        );
        Department department = departmentRepository.saveAndFlush(
                new Department(facility, "Khoa kiểm thử", null)
        );

        assertThat(organization.getId()).isNotNull();
        assertThat(facility.getOrganization().getId()).isEqualTo(organization.getId());
        assertThat(department.getFacility().getId()).isEqualTo(facility.getId());
        assertThat(department.getCreatedAt()).isNotNull();
    }
}
