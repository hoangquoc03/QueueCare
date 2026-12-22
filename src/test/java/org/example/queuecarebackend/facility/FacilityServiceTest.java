package org.example.queuecarebackend.facility;

import org.example.queuecarebackend.common.exception.ResourceNotFoundException;
import org.example.queuecarebackend.common.exception.BusinessException;
import org.example.queuecarebackend.common.persistence.RecordStatus;
import org.example.queuecarebackend.facility.dto.FacilityRequest;
import org.example.queuecarebackend.facility.entity.Facility;
import org.example.queuecarebackend.facility.repository.FacilityRepository;
import org.example.queuecarebackend.facility.service.FacilityService;
import org.example.queuecarebackend.identity.entity.Account;
import org.example.queuecarebackend.identity.entity.AdminScope;
import org.example.queuecarebackend.organization.entity.Organization;
import org.example.queuecarebackend.organization.repository.OrganizationRepository;
import org.example.queuecarebackend.identity.service.AuthorizationService;
import org.example.queuecarebackend.identity.service.AuditService;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;

import java.lang.reflect.Field;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.doThrow;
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

    @Test
    void facilityAdminCanUpdateAssignedFacilityWithoutChangingOrganization() {
        FacilityUpdateSetup setup = facilityUpdateSetup(AdminScope.FACILITY);

        var response = service.update(setup.facilityId(), new FacilityRequest(
                setup.organizationA().getId(),
                "Updated Facility",
                "Updated Address",
                null,
                null
        ));

        assertThat(response.organizationId()).isEqualTo(setup.organizationA().getId());
        assertThat(response.name()).isEqualTo("Updated Facility");
        assertThat(setup.facility().getOrganization()).isSameAs(setup.organizationA());
        verify(authorizationService).ensureFacilityScope(
                setup.organizationA().getId(), setup.facilityId()
        );
        verify(authorizationService, never()).ensureFacilityScope(setup.organizationA().getId(), null);
    }

    @Test
    void facilityAdminCannotMoveAssignedFacilityToAnotherOrganization() {
        FacilityUpdateSetup setup = facilityUpdateSetup(AdminScope.FACILITY);

        assertThatThrownBy(() -> service.update(setup.facilityId(), new FacilityRequest(
                setup.organizationB().getId(),
                "Moved Facility",
                "Updated Address",
                null,
                null
        ))).isInstanceOf(BusinessException.class)
                .hasFieldOrPropertyWithValue("status", HttpStatus.FORBIDDEN);

        assertThat(setup.facility().getOrganization()).isSameAs(setup.organizationA());
        assertThat(setup.facility().getName()).isEqualTo("Original Facility");
        verify(facilityRepository, never()).existsByOrganizationIdAndNameIgnoreCaseAndIdNot(
                setup.organizationB().getId(), "Moved Facility", setup.facilityId()
        );
    }

    @Test
    void facilityAdminCannotUpdateAnotherFacilityInTheSameOrganization() {
        FacilityUpdateSetup setup = facilityUpdateSetup(AdminScope.FACILITY);
        UUID otherFacilityId = UUID.randomUUID();
        Facility otherFacility = new Facility(
                setup.organizationA(), "Other Facility", "Other Address", null, null
        );
        setId(otherFacility, otherFacilityId);
        when(facilityRepository.findById(otherFacilityId))
                .thenReturn(java.util.Optional.of(otherFacility));
        doThrow(new BusinessException("Out of scope", HttpStatus.FORBIDDEN))
                .when(authorizationService)
                .ensureFacilityScope(setup.organizationA().getId(), otherFacilityId);

        assertThatThrownBy(() -> service.update(otherFacilityId, new FacilityRequest(
                setup.organizationA().getId(),
                "Unauthorized Update",
                "Rejected Address",
                null,
                null
        ))).isInstanceOf(BusinessException.class);

        assertThat(otherFacility.getName()).isEqualTo("Other Facility");
        assertThat(otherFacility.getOrganization()).isSameAs(setup.organizationA());
    }

    @Test
    void organizationAdminCanUpdateFacilityWithinOwnOrganization() {
        FacilityUpdateSetup setup = facilityUpdateSetup(AdminScope.ORGANIZATION);

        var response = service.update(setup.facilityId(), new FacilityRequest(
                setup.organizationA().getId(),
                "Updated Facility",
                "Updated Address",
                null,
                null
        ));

        assertThat(response.organizationId()).isEqualTo(setup.organizationA().getId());
        assertThat(response.name()).isEqualTo("Updated Facility");
        verify(authorizationService).ensureFacilityScope(
                setup.organizationA().getId(), setup.facilityId()
        );
        verify(authorizationService).ensureFacilityScope(setup.organizationA().getId(), null);
    }

    @Test
    void organizationAdminCannotMoveFacilityOutsideOwnOrganization() {
        FacilityUpdateSetup setup = facilityUpdateSetup(AdminScope.ORGANIZATION);
        doThrow(new BusinessException("Out of scope", HttpStatus.FORBIDDEN))
                .when(authorizationService)
                .ensureFacilityScope(setup.organizationB().getId(), null);

        assertThatThrownBy(() -> service.update(setup.facilityId(), new FacilityRequest(
                setup.organizationB().getId(),
                "Moved Facility",
                "Updated Address",
                null,
                null
        ))).isInstanceOf(BusinessException.class);

        assertThat(setup.facility().getOrganization()).isSameAs(setup.organizationA());
        assertThat(setup.facility().getName()).isEqualTo("Original Facility");
    }

    @Test
    void systemAdminCanMoveFacilityAcrossOrganizations() {
        FacilityUpdateSetup setup = facilityUpdateSetup(AdminScope.SYSTEM);

        var response = service.update(setup.facilityId(), new FacilityRequest(
                setup.organizationB().getId(),
                "Moved Facility",
                "Updated Address",
                null,
                null
        ));

        assertThat(response.organizationId()).isEqualTo(setup.organizationB().getId());
        assertThat(setup.facility().getOrganization()).isSameAs(setup.organizationB());
        verify(authorizationService).ensureFacilityScope(
                setup.organizationA().getId(), setup.facilityId()
        );
        verify(authorizationService).ensureFacilityScope(setup.organizationB().getId(), null);
    }

    private FacilityUpdateSetup facilityUpdateSetup(AdminScope scope) {
        UUID organizationAId = UUID.randomUUID();
        UUID organizationBId = UUID.randomUUID();
        UUID facilityId = UUID.randomUUID();
        Organization organizationA = new Organization("Organization A", null, null);
        Organization organizationB = new Organization("Organization B", null, null);
        setId(organizationA, organizationAId);
        setId(organizationB, organizationBId);
        Facility facility = new Facility(organizationA, "Original Facility", "Original Address", null, null);
        setId(facility, facilityId);
        Account actor = new Account("admin@example.test", "test-only-hash", "Admin", null);
        actor.assignAdminScope(scope, scope == AdminScope.SYSTEM ? null : organizationAId,
                scope == AdminScope.FACILITY ? facilityId : null);

        when(facilityRepository.findById(facilityId)).thenReturn(java.util.Optional.of(facility));
        when(organizationRepository.findById(organizationAId))
                .thenReturn(java.util.Optional.of(organizationA));
        when(organizationRepository.findById(organizationBId))
                .thenReturn(java.util.Optional.of(organizationB));
        when(authorizationService.currentAccount()).thenReturn(actor);

        return new FacilityUpdateSetup(facility, facilityId, organizationA, organizationB);
    }

    private record FacilityUpdateSetup(
            Facility facility,
            UUID facilityId,
            Organization organizationA,
            Organization organizationB
    ) {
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
