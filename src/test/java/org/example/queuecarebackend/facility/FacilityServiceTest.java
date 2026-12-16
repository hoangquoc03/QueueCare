package org.example.queuecarebackend.facility;

import org.example.queuecarebackend.common.exception.ResourceNotFoundException;
import org.example.queuecarebackend.facility.dto.FacilityRequest;
import org.example.queuecarebackend.facility.repository.FacilityRepository;
import org.example.queuecarebackend.facility.service.FacilityService;
import org.example.queuecarebackend.organization.repository.OrganizationRepository;
import org.example.queuecarebackend.identity.service.AuthorizationService;
import org.example.queuecarebackend.identity.service.AuditService;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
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
}
