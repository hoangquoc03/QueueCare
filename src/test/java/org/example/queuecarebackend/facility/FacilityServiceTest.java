package org.example.queuecarebackend.facility;

import org.example.queuecarebackend.common.exception.ResourceNotFoundException;
import org.example.queuecarebackend.common.persistence.RecordStatus;
import org.example.queuecarebackend.facility.dto.FacilityRequest;
import org.example.queuecarebackend.facility.entity.Facility;
import org.example.queuecarebackend.facility.repository.FacilityRepository;
import org.example.queuecarebackend.facility.service.FacilityService;
import org.example.queuecarebackend.organization.entity.Organization;
import org.example.queuecarebackend.organization.repository.OrganizationRepository;
import org.example.queuecarebackend.identity.service.AuthorizationService;
import org.example.queuecarebackend.identity.service.AuditService;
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

class FacilityServiceTest {
    private final FacilityRepository facilityRepository = mock(FacilityRepository.class);
    private final OrganizationRepository organizationRepository = mock(OrganizationRepository.class);
    private final AuthorizationService authorizationService = mock(AuthorizationService.class);
    private final AuditService auditService = mock(AuditService.class);
    private final FacilityService service =
            new FacilityService(facilityRepository, organizationRepository, authorizationService, auditService);

    @Test
    void createRejectsMissingOrganization() {
        UUID organizationId = UUID.randomUUID();
        when(organizationRepository.findById(organizationId)).thenReturn(java.util.Optional.empty());

        assertThatThrownBy(() -> service.create(new FacilityRequest(
                organizationId,
                "Cơ sở A",
                "Địa chỉ",
                null,
                null
        )))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Không tìm thấy tổ chức");
    }

    @Test
    void findAllUsesDiscoverableQueryWithBothFilters() {
        var pageable = PageRequest.of(0, 20);
        when(facilityRepository.findDiscoverable(" Clinic ", " Street ", pageable))
                .thenReturn(new PageImpl<>(java.util.List.of(), pageable, 0));

        var result = service.findAll(" Clinic ", " Street ", pageable);

        assertThat(result.content()).isEmpty();
        verify(facilityRepository).findDiscoverable(" Clinic ", " Street ", pageable);
    }

    @Test
    void findByOrganizationUsesDiscoverableQueryOnlyForActiveParent() {
        UUID organizationId = UUID.randomUUID();
        Organization organization = new Organization("Active Org", null, null);
        setId(organization, organizationId);
        var pageable = PageRequest.of(0, 20);
        when(organizationRepository.findById(organizationId))
                .thenReturn(java.util.Optional.of(organization));
        when(facilityRepository.findDiscoverableByOrganizationId(
                organizationId, " Clinic ", " Address ", pageable
        )).thenReturn(new PageImpl<>(java.util.List.of(), pageable, 0));

        var result = service.findByOrganization(
                organizationId, " Clinic ", " Address ", pageable
        );

        assertThat(result.content()).isEmpty();
        verify(facilityRepository).findDiscoverableByOrganizationId(
                organizationId, " Clinic ", " Address ", pageable
        );
    }

    @Test
    void findByOrganizationRejectsInactiveParentBeforeChildQuery() {
        UUID organizationId = UUID.randomUUID();
        Organization organization = new Organization("Inactive Org", null, null);
        organization.changeStatus(RecordStatus.INACTIVE);
        when(organizationRepository.findById(organizationId))
                .thenReturn(java.util.Optional.of(organization));

        assertThatThrownBy(() -> service.findByOrganization(
                organizationId, null, null, PageRequest.of(0, 20)
        )).isInstanceOf(ResourceNotFoundException.class);

        verify(facilityRepository, never()).findDiscoverableByOrganizationId(
                organizationId, null, null, PageRequest.of(0, 20)
        );
    }

    @Test
    void findByOrganizationRejectsMissingParentBeforeChildQuery() {
        UUID organizationId = UUID.randomUUID();
        var pageable = PageRequest.of(0, 20);
        when(organizationRepository.findById(organizationId)).thenReturn(java.util.Optional.empty());

        assertThatThrownBy(() -> service.findByOrganization(organizationId, null, null, pageable))
                .isInstanceOf(ResourceNotFoundException.class);

        verify(facilityRepository, never()).findDiscoverableByOrganizationId(
                organizationId, null, null, pageable
        );
    }

    @Test
    void findByIdRejectsFacilityWithInactiveOrganization() {
        UUID facilityId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        Organization organization = new Organization("Inactive Org", null, null);
        organization.changeStatus(RecordStatus.INACTIVE);
        setId(organization, organizationId);
        Facility facility = new Facility(organization, "Clinic", "Street", null, null);
        when(facilityRepository.findById(facilityId)).thenReturn(java.util.Optional.of(facility));
        when(organizationRepository.findById(organizationId))
                .thenReturn(java.util.Optional.of(organization));

        assertThatThrownBy(() -> service.findById(facilityId))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void findByIdRejectsFacilityWithMissingOrganization() {
        UUID facilityId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        Organization organization = new Organization("Org", null, null);
        setId(organization, organizationId);
        Facility facility = new Facility(organization, "Clinic", "Street", null, null);
        when(facilityRepository.findById(facilityId)).thenReturn(java.util.Optional.of(facility));
        when(organizationRepository.findById(organizationId)).thenReturn(java.util.Optional.empty());

        assertThatThrownBy(() -> service.findById(facilityId))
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
