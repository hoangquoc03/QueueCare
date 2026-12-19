package org.example.queuecarebackend.department;

import org.example.queuecarebackend.common.exception.ResourceNotFoundException;
import org.example.queuecarebackend.common.persistence.RecordStatus;
import org.example.queuecarebackend.department.dto.DepartmentRequest;
import org.example.queuecarebackend.department.entity.Department;
import org.example.queuecarebackend.department.repository.DepartmentRepository;
import org.example.queuecarebackend.department.service.DepartmentService;
import org.example.queuecarebackend.facility.entity.Facility;
import org.example.queuecarebackend.facility.repository.FacilityRepository;
import org.example.queuecarebackend.identity.service.AuthorizationService;
import org.example.queuecarebackend.identity.service.AuditService;
import org.example.queuecarebackend.organization.entity.Organization;
import org.example.queuecarebackend.organization.repository.OrganizationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.lang.reflect.Field;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DepartmentServiceTest {
    private final DepartmentRepository departmentRepository = mock(DepartmentRepository.class);
    private final FacilityRepository facilityRepository = mock(FacilityRepository.class);
    private final OrganizationRepository organizationRepository = mock(OrganizationRepository.class);
    private final AuthorizationService authorizationService = mock(AuthorizationService.class);
    private final AuditService auditService = mock(AuditService.class);
    private final DepartmentService service =
            new DepartmentService(
                    departmentRepository,
                    facilityRepository,
                    organizationRepository,
                    authorizationService,
                    auditService
            );

    @Test
    void createRejectsMissingFacility() {
        UUID facilityId = UUID.randomUUID();
        when(facilityRepository.findById(facilityId)).thenReturn(java.util.Optional.empty());

        assertThatThrownBy(() -> service.create(new DepartmentRequest(
                facilityId,
                "Khoa Nội",
                null
        )))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Không tìm thấy cơ sở y tế");
    }

    @Test
    void findAllUsesDiscoverableQueryWithFilterAndPageable() {
        var pageable = PageRequest.of(0, 20);
        when(departmentRepository.findDiscoverable(" Khoa ", pageable))
                .thenReturn(new PageImpl<>(java.util.List.of(), pageable, 0));

        var result = service.findAll(" Khoa ", pageable);

        assertThat(result.content()).isEmpty();
        verify(departmentRepository).findDiscoverable(" Khoa ", pageable);
    }

    @Test
    void findByFacilityChecksActiveHierarchyBeforeDiscoverableQuery() {
        UUID organizationId = UUID.randomUUID();
        UUID facilityId = UUID.randomUUID();
        Organization organization = new Organization("Org", null, null);
        setId(organization, organizationId);
        Facility facility = new Facility(organization, "Facility", "Address", null, null);
        when(facilityRepository.findById(facilityId)).thenReturn(java.util.Optional.of(facility));
        when(organizationRepository.findById(organizationId))
                .thenReturn(java.util.Optional.of(organization));
        var pageable = PageRequest.of(0, 20);
        when(departmentRepository.findDiscoverableByFacilityId(facilityId, " Khoa ", pageable))
                .thenReturn(new PageImpl<>(java.util.List.of(), pageable, 0));

        var result = service.findByFacility(facilityId, " Khoa ", pageable);

        assertThat(result.content()).isEmpty();
        verify(departmentRepository).findDiscoverableByFacilityId(facilityId, " Khoa ", pageable);
    }

    @Test
    void findByFacilityRejectsInactiveFacilityBeforeChildQuery() {
        UUID facilityId = UUID.randomUUID();
        Facility facility = new Facility(new Organization("Org", null, null), "Facility", "Address", null, null);
        facility.changeStatus(RecordStatus.INACTIVE);
        when(facilityRepository.findById(facilityId)).thenReturn(java.util.Optional.of(facility));
        var pageable = PageRequest.of(0, 20);

        assertThatThrownBy(() -> service.findByFacility(facilityId, null, pageable))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(departmentRepository, never()).findDiscoverableByFacilityId(facilityId, null, pageable);
    }

    @Test
    void findByFacilityRejectsMissingFacilityBeforeChildQuery() {
        UUID facilityId = UUID.randomUUID();
        var pageable = PageRequest.of(0, 20);
        when(facilityRepository.findById(facilityId)).thenReturn(java.util.Optional.empty());

        assertThatThrownBy(() -> service.findByFacility(facilityId, null, pageable))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(departmentRepository, never()).findDiscoverableByFacilityId(facilityId, null, pageable);
    }

    @Test
    void findByFacilityRejectsInactiveOrganizationBeforeChildQuery() {
        UUID organizationId = UUID.randomUUID();
        UUID facilityId = UUID.randomUUID();
        Organization organization = new Organization("Org", null, null);
        organization.changeStatus(RecordStatus.INACTIVE);
        setId(organization, organizationId);
        Facility facility = new Facility(organization, "Facility", "Address", null, null);
        when(facilityRepository.findById(facilityId)).thenReturn(java.util.Optional.of(facility));
        when(organizationRepository.findById(organizationId))
                .thenReturn(java.util.Optional.of(organization));
        var pageable = PageRequest.of(0, 20);

        assertThatThrownBy(() -> service.findByFacility(facilityId, null, pageable))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(departmentRepository, never()).findDiscoverableByFacilityId(facilityId, null, pageable);
    }

    @Test
    void findByFacilityRejectsMissingOrganizationBeforeChildQuery() {
        UUID organizationId = UUID.randomUUID();
        UUID facilityId = UUID.randomUUID();
        Organization organization = new Organization("Org", null, null);
        setId(organization, organizationId);
        Facility facility = new Facility(organization, "Facility", "Address", null, null);
        when(facilityRepository.findById(facilityId)).thenReturn(java.util.Optional.of(facility));
        when(organizationRepository.findById(organizationId)).thenReturn(java.util.Optional.empty());
        var pageable = PageRequest.of(0, 20);

        assertThatThrownBy(() -> service.findByFacility(facilityId, null, pageable))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(departmentRepository, never()).findDiscoverableByFacilityId(facilityId, null, pageable);
    }

    @Test
    void findByIdRejectsDepartmentWithInactiveAncestor() {
        UUID departmentId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID facilityId = UUID.randomUUID();
        Organization organization = new Organization("Org", null, null);
        organization.changeStatus(RecordStatus.INACTIVE);
        setId(organization, organizationId);
        Facility facility = new Facility(organization, "Facility", "Address", null, null);
        setId(facility, facilityId);
        Department department = new Department(facility, "Department", null);
        when(departmentRepository.findById(departmentId)).thenReturn(java.util.Optional.of(department));
        when(facilityRepository.findById(facilityId)).thenReturn(java.util.Optional.of(facility));
        when(organizationRepository.findById(organizationId))
                .thenReturn(java.util.Optional.of(organization));

        assertThatThrownBy(() -> service.findById(departmentId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void findByIdRejectsDepartmentWithInactiveFacility() {
        UUID departmentId = UUID.randomUUID();
        UUID facilityId = UUID.randomUUID();
        Facility facility = new Facility(new Organization("Org", null, null), "Facility", "Address", null, null);
        facility.changeStatus(RecordStatus.INACTIVE);
        setId(facility, facilityId);
        Department department = new Department(facility, "Department", null);
        when(departmentRepository.findById(departmentId)).thenReturn(java.util.Optional.of(department));
        when(facilityRepository.findById(facilityId)).thenReturn(java.util.Optional.of(facility));

        assertThatThrownBy(() -> service.findById(departmentId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void findByIdRejectsDepartmentWithMissingFacility() {
        UUID departmentId = UUID.randomUUID();
        UUID facilityId = UUID.randomUUID();
        Facility facility = new Facility(new Organization("Org", null, null), "Facility", "Address", null, null);
        setId(facility, facilityId);
        Department department = new Department(facility, "Department", null);
        when(departmentRepository.findById(departmentId)).thenReturn(java.util.Optional.of(department));
        when(facilityRepository.findById(facilityId)).thenReturn(java.util.Optional.empty());

        assertThatThrownBy(() -> service.findById(departmentId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void findByIdRejectsDepartmentWithMissingOrganization() {
        UUID departmentId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        UUID facilityId = UUID.randomUUID();
        Organization organization = new Organization("Org", null, null);
        setId(organization, organizationId);
        Facility facility = new Facility(organization, "Facility", "Address", null, null);
        setId(facility, facilityId);
        Department department = new Department(facility, "Department", null);
        when(departmentRepository.findById(departmentId)).thenReturn(java.util.Optional.of(department));
        when(facilityRepository.findById(facilityId)).thenReturn(java.util.Optional.of(facility));
        when(organizationRepository.findById(organizationId)).thenReturn(java.util.Optional.empty());

        assertThatThrownBy(() -> service.findById(departmentId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    private void setId(Object entity, UUID id) {
        try {
            Field field = entity.getClass().getSuperclass().getDeclaredField("id");
            field.setAccessible(true);
            field.set(entity, id);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
