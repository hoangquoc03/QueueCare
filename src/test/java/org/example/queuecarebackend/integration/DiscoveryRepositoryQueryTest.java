package org.example.queuecarebackend.integration;

import org.example.queuecarebackend.common.persistence.DiscoveryQuerySupport;
import org.example.queuecarebackend.common.persistence.InvalidDiscoveryQueryException;
import org.example.queuecarebackend.common.persistence.RecordStatus;
import org.example.queuecarebackend.department.entity.Department;
import org.example.queuecarebackend.department.repository.DepartmentRepository;
import org.example.queuecarebackend.facility.entity.Facility;
import org.example.queuecarebackend.facility.repository.FacilityRepository;
import org.example.queuecarebackend.organization.entity.Organization;
import org.example.queuecarebackend.organization.repository.OrganizationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@org.springframework.test.context.ContextConfiguration(initializers = org.example.queuecarebackend.testsupport.H2DatasourceIsolationGuard.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "spring.datasource.url=jdbc:h2:mem:discovery-repository;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "queuecare.jwt.secret=test-only-discovery-repository-secret"
})
@Transactional
class DiscoveryRepositoryQueryTest {
    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private FacilityRepository facilityRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    private Organization activeOrganization;
    private Organization secondActiveOrganization;
    private Organization inactiveOrganization;
    private Facility activeFacility;
    private Facility secondActiveFacility;
    private Facility inactiveFacility;
    private Facility facilityUnderInactiveOrganization;

    @BeforeEach
    void createHierarchyFixtures() {
        activeOrganization = organizationRepository.saveAndFlush(
                new Organization("Hospital Nội", null, null)
        );
        secondActiveOrganization = organizationRepository.saveAndFlush(
                new Organization("Hospital Secondary", null, null)
        );
        inactiveOrganization = new Organization("Hospital Hidden", null, null);
        inactiveOrganization.changeStatus(RecordStatus.INACTIVE);
        inactiveOrganization = organizationRepository.saveAndFlush(inactiveOrganization);

        activeFacility = facilityRepository.saveAndFlush(
                new Facility(activeOrganization, "Cơ sở Nội %_", "Đường Nội %_", null, null)
        );
        secondActiveFacility = facilityRepository.saveAndFlush(
                new Facility(activeOrganization, "Cơ sở noi", "Đường noi", null, null)
        );
        facilityRepository.saveAndFlush(
                new Facility(activeOrganization, "Trung tâm", "Địa chỉ một", null, null)
        );
        facilityRepository.saveAndFlush(
                new Facility(secondActiveOrganization, "Trung tâm", "Địa chỉ hai", null, null)
        );
        inactiveFacility = new Facility(activeOrganization, "Cơ sở inactive", "Địa chỉ inactive", null, null);
        inactiveFacility.changeStatus(RecordStatus.INACTIVE);
        inactiveFacility = facilityRepository.saveAndFlush(inactiveFacility);
        facilityUnderInactiveOrganization = facilityRepository.saveAndFlush(
                new Facility(inactiveOrganization, "Cơ sở hidden", "Địa chỉ hidden", null, null)
        );

        departmentRepository.saveAndFlush(new Department(activeFacility, "Khoa Nội %_", null));
        departmentRepository.saveAndFlush(new Department(activeFacility, "Khoa Ngoại", null));
        departmentRepository.saveAndFlush(new Department(activeFacility, "Khoa chung", null));
        departmentRepository.saveAndFlush(new Department(secondActiveFacility, "Khoa noi", null));
        departmentRepository.saveAndFlush(new Department(secondActiveFacility, "Khoa chung", null));
        departmentRepository.saveAndFlush(new Department(inactiveFacility, "Khoa hidden facility", null));
        departmentRepository.saveAndFlush(
                new Department(facilityUnderInactiveOrganization, "Khoa hidden organization", null)
        );

        Department inactiveDepartment = new Department(activeFacility, "Khoa inactive", null);
        inactiveDepartment.changeStatus(RecordStatus.INACTIVE);
        departmentRepository.saveAndFlush(inactiveDepartment);
    }

    @Test
    void organizationQueryFiltersByActiveStatusAndSearchesTrimmedLiteralCaseInsensitiveText() {
        organizationRepository.saveAndFlush(new Organization("Care %_ Center", null, null));
        Organization inactiveKeywordMatch = new Organization("Inactive NỘI", null, null);
        inactiveKeywordMatch.changeStatus(RecordStatus.INACTIVE);
        organizationRepository.saveAndFlush(inactiveKeywordMatch);

        Page<Organization> activePage = organizationRepository.findDiscoverable(null, PageRequest.of(0, 20));
        assertThat(activePage.getTotalElements()).isEqualTo(3);
        assertThat(organizationRepository.findDiscoverable(" \t ", PageRequest.of(0, 20)).getTotalElements())
                .isEqualTo(3);
        assertThat(organizationRepository.findDiscoverable(" NỘI ", PageRequest.of(0, 20))
                .getContent()).extracting(Organization::getName).containsExactly("Hospital Nội");
        assertThat(organizationRepository.findDiscoverable("NỘI", PageRequest.of(0, 20)).getTotalElements())
                .isEqualTo(1);
        assertThat(organizationRepository.findDiscoverable("noi", PageRequest.of(0, 20)).getContent()).isEmpty();
        assertThat(organizationRepository.findDiscoverable("%_", PageRequest.of(0, 20))
                .getContent()).extracting(Organization::getName).containsExactly("Care %_ Center");

        Page<Organization> firstPage = organizationRepository.findDiscoverable(null, PageRequest.of(0, 2));
        assertThat(firstPage.getNumberOfElements()).isEqualTo(2);
        assertThat(firstPage.getTotalElements()).isEqualTo(3);
        assertThat(firstPage.getTotalPages()).isEqualTo(2);
        assertThat(organizationRepository.findDiscoverable(null, PageRequest.of(0, 2)).getContent())
                .extracting(Organization::getId)
                .containsExactlyElementsOf(firstPage.getContent().stream().map(Organization::getId).toList());
    }

    @Test
    void searchEscapesPercentUnderscoreAndBackslashAsLiterals() {
        organizationRepository.saveAndFlush(new Organization("Care 100% Center", null, null));
        organizationRepository.saveAndFlush(new Organization("Care 100X Center", null, null));
        organizationRepository.saveAndFlush(new Organization("Care A_B Center", null, null));
        organizationRepository.saveAndFlush(new Organization("Care AxB Center", null, null));
        organizationRepository.saveAndFlush(new Organization("Care C\\D Center", null, null));
        organizationRepository.saveAndFlush(new Organization("Care CD Center", null, null));

        assertThat(organizationRepository.findDiscoverable("100%", PageRequest.of(0, 20))
                .getContent()).extracting(Organization::getName).containsExactly("Care 100% Center");
        assertThat(organizationRepository.findDiscoverable("A_B", PageRequest.of(0, 20))
                .getContent()).extracting(Organization::getName).containsExactly("Care A_B Center");
        assertThat(organizationRepository.findDiscoverable("C\\D", PageRequest.of(0, 20))
                .getContent()).extracting(Organization::getName).containsExactly("Care C\\D Center");
    }

    @Test
    void facilityQueriesEnforceActiveOrganizationAndCombineEscapedSearchFilters() {
        Page<Facility> allFacilities = facilityRepository.findDiscoverable(null, null, PageRequest.of(0, 20));
        assertThat(allFacilities.getTotalElements()).isEqualTo(4);
        assertThat(allFacilities.getContent())
                .extracting(Facility::getOrganization)
                .extracting(Organization::getStatus)
                .containsOnly(RecordStatus.ACTIVE);

        Page<Facility> matching = facilityRepository.findDiscoverable(
                "  NỘI ", " NỘI ", PageRequest.of(0, 20)
        );
        assertThat(matching.getContent()).containsExactly(activeFacility);
        assertThat(facilityRepository.findDiscoverable(
                "NỘI", "noi", PageRequest.of(0, 20)
        ).getContent()).isEmpty();
        assertThat(facilityRepository.findDiscoverable(
                null, "%_", PageRequest.of(0, 20)
        ).getContent()).containsExactly(activeFacility);

        Page<Facility> scoped = facilityRepository.findDiscoverableByOrganizationId(
                activeOrganization.getId(), " ", null, PageRequest.of(0, 20)
        );
        assertThat(scoped.getTotalElements()).isEqualTo(3);
        assertThat(facilityRepository.findDiscoverableByOrganizationId(
                inactiveOrganization.getId(), null, null, PageRequest.of(0, 20)
        ).getContent()).isEmpty();

        Page<Facility> firstPage = facilityRepository.findDiscoverable(null, null, PageRequest.of(0, 2));
        Page<Facility> nextPage = facilityRepository.findDiscoverable(null, null, PageRequest.of(1, 2));
        assertThat(firstPage.getTotalElements()).isEqualTo(4);
        assertThat(firstPage.getNumberOfElements()).isEqualTo(2);
        assertThat(nextPage.getNumberOfElements()).isEqualTo(2);
        assertThat(firstPage.getContent()).doesNotContainAnyElementsOf(nextPage.getContent());
        assertThat(facilityRepository.findDiscoverable(null, null, PageRequest.of(0, 2)).getContent())
                .extracting(Facility::getId)
                .containsExactlyElementsOf(firstPage.getContent().stream().map(Facility::getId).toList());

        var idAscendingTies = facilityRepository.findAll(Sort.by(Sort.Direction.ASC, "id")).stream()
                .filter(facility -> facility.getName().equals("Trung tâm"))
                .map(Facility::getId)
                .toList();
        var nameAscendingTies = facilityRepository.findDiscoverable(
                        null, null, PageRequest.of(0, 20, Sort.by(Sort.Direction.ASC, "name")))
                .getContent().stream()
                .filter(facility -> facility.getName().equals("Trung tâm"))
                .map(Facility::getId)
                .toList();
        var nameDescendingTies = facilityRepository.findDiscoverable(
                        null, null, PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "name")))
                .getContent().stream()
                .filter(facility -> facility.getName().equals("Trung tâm"))
                .map(Facility::getId)
                .toList();
        assertThat(idAscendingTies).hasSize(2);
        assertThat(nameAscendingTies).containsExactlyElementsOf(idAscendingTies);
        assertThat(nameDescendingTies).containsExactlyElementsOf(idAscendingTies);

        Facility activeNameMatchWrongAddress = facilityRepository.saveAndFlush(
                new Facility(activeOrganization, "Cơ sở NỘI wrong-address", "Đường noi", null, null)
        );
        Facility inactiveNameAndAddressMatch = new Facility(
                activeOrganization, "Cơ sở NỘI inactive", "Đường NỘI", null, null
        );
        inactiveNameAndAddressMatch.changeStatus(RecordStatus.INACTIVE);
        facilityRepository.saveAndFlush(inactiveNameAndAddressMatch);
        facilityRepository.saveAndFlush(
                new Facility(inactiveOrganization, "Cơ sở NỘI hidden", "Đường NỘI", null, null)
        );
        Page<Facility> filteredCount = facilityRepository.findDiscoverable(
                "NỘI", "NỘI", PageRequest.of(0, 20)
        );
        assertThat(filteredCount.getContent()).containsExactly(activeFacility);
        assertThat(filteredCount.getContent()).doesNotContain(activeNameMatchWrongAddress);
        assertThat(filteredCount.getTotalElements()).isEqualTo(1);
    }

    @Test
    void departmentQueriesRequireActiveDepartmentFacilityAndOrganization() {
        Page<Department> allDepartments = departmentRepository.findDiscoverable(null, PageRequest.of(0, 20));
        assertThat(allDepartments.getTotalElements()).isEqualTo(5);

        assertThat(departmentRepository.findDiscoverable(" NỘI ", PageRequest.of(0, 20))
                .getContent()).extracting(Department::getName).containsExactly("Khoa Nội %_");
        assertThat(departmentRepository.findDiscoverable("noi", PageRequest.of(0, 20))
                .getContent()).extracting(Department::getName).containsExactly("Khoa noi");
        assertThat(departmentRepository.findDiscoverable("%_", PageRequest.of(0, 20))
                .getContent()).extracting(Department::getName).containsExactly("Khoa Nội %_");
        assertThat(departmentRepository.findDiscoverableByFacilityId(
                activeFacility.getId(), " ", PageRequest.of(0, 20)
        ).getTotalElements()).isEqualTo(3);
        assertThat(departmentRepository.findDiscoverableByFacilityId(
                inactiveFacility.getId(), null, PageRequest.of(0, 20)
        ).getContent()).isEmpty();
        assertThat(departmentRepository.findDiscoverableByFacilityId(
                facilityUnderInactiveOrganization.getId(), null, PageRequest.of(0, 20)
        ).getContent()).isEmpty();

        Page<Department> firstPage = departmentRepository.findDiscoverable(null, PageRequest.of(0, 2));
        assertThat(firstPage.getTotalElements()).isEqualTo(5);
        assertThat(firstPage.getTotalPages()).isEqualTo(3);
        assertThat(departmentRepository.findDiscoverable(null, PageRequest.of(0, 2)).getContent())
                .extracting(Department::getId)
                .containsExactlyElementsOf(firstPage.getContent().stream().map(Department::getId).toList());

        Department inactiveNameMatch = new Department(activeFacility, "Khoa Nội inactive", null);
        inactiveNameMatch.changeStatus(RecordStatus.INACTIVE);
        departmentRepository.saveAndFlush(inactiveNameMatch);
        departmentRepository.saveAndFlush(new Department(inactiveFacility, "Khoa Nội hidden facility", null));
        departmentRepository.saveAndFlush(
                new Department(facilityUnderInactiveOrganization, "Khoa Nội hidden organization", null)
        );
        Page<Department> keywordCount = departmentRepository.findDiscoverable("NỘI", PageRequest.of(0, 20));
        assertThat(keywordCount.getContent()).extracting(Department::getName)
                .containsExactly("Khoa Nội %_");
        assertThat(keywordCount.getTotalElements()).isEqualTo(1);
    }

    @Test
    void querySupportEnforcesSourceLengthLimitsAndInternalStableSort() {
        assertThat(DiscoveryQuerySupport.containsPattern("x".repeat(150), 150)).isNotNull();
        assertThat(DiscoveryQuerySupport.containsPattern("x".repeat(500), 500)).isNotNull();
        assertThatThrownBy(() -> organizationRepository.findDiscoverable("x".repeat(151), PageRequest.of(0, 20)))
                .isInstanceOf(InvalidDiscoveryQueryException.class);
        assertThatThrownBy(() -> facilityRepository.findDiscoverable(
                null, "x".repeat(501), PageRequest.of(0, 20)
        )).isInstanceOf(InvalidDiscoveryQueryException.class);
        assertThatThrownBy(() -> departmentRepository.findDiscoverable("x".repeat(151), PageRequest.of(0, 20)))
                .isInstanceOf(InvalidDiscoveryQueryException.class);
        assertThatThrownBy(() -> organizationRepository.findDiscoverable(null, PageRequest.of(0, 101)))
                .isInstanceOf(InvalidDiscoveryQueryException.class);
        assertThat(organizationRepository.findDiscoverable(null, PageRequest.of(0, 1)).getSize()).isEqualTo(1);
        assertThat(organizationRepository.findDiscoverable(null, PageRequest.of(0, 100)).getSize()).isEqualTo(100);

        Pageable negativePage = mock(Pageable.class);
        when(negativePage.isUnpaged()).thenReturn(false);
        when(negativePage.getPageNumber()).thenReturn(-1);
        when(negativePage.getPageSize()).thenReturn(20);
        assertThatThrownBy(() -> DiscoveryQuerySupport.withStableNameSort(negativePage))
                .isInstanceOf(InvalidDiscoveryQueryException.class);

        var defaultSort = DiscoveryQuerySupport.withStableNameSort(PageRequest.of(0, 10)).getSort().toList();
        assertThat(defaultSort).extracting(Sort.Order::getProperty).containsExactly("name", "id");
        assertThat(defaultSort).extracting(Sort.Order::getDirection)
                .containsExactly(Sort.Direction.ASC, Sort.Direction.ASC);

        var descendingSort = DiscoveryQuerySupport.withStableNameSort(
                PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "name"))
        ).getSort().toList();
        assertThat(descendingSort).extracting(Sort.Order::getProperty).containsExactly("name", "id");
        assertThat(descendingSort).extracting(Sort.Order::getDirection)
                .containsExactly(Sort.Direction.DESC, Sort.Direction.ASC);
        assertThatThrownBy(() -> DiscoveryQuerySupport.withStableNameSort(
                PageRequest.of(0, 10, Sort.by(Sort.Direction.ASC, "id"))
        )).isInstanceOf(InvalidDiscoveryQueryException.class);
    }
}
