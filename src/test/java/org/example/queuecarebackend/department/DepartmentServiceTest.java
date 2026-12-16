package org.example.queuecarebackend.department;

import org.example.queuecarebackend.common.exception.ResourceNotFoundException;
import org.example.queuecarebackend.department.dto.DepartmentRequest;
import org.example.queuecarebackend.department.repository.DepartmentRepository;
import org.example.queuecarebackend.department.service.DepartmentService;
import org.example.queuecarebackend.facility.repository.FacilityRepository;
import org.example.queuecarebackend.identity.service.AuthorizationService;
import org.example.queuecarebackend.identity.service.AuditService;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DepartmentServiceTest {
    private final DepartmentRepository departmentRepository = mock(DepartmentRepository.class);
    private final FacilityRepository facilityRepository = mock(FacilityRepository.class);
    private final AuthorizationService authorizationService = mock(AuthorizationService.class);
    private final AuditService auditService = mock(AuditService.class);
    private final DepartmentService service =
            new DepartmentService(departmentRepository, facilityRepository, authorizationService, auditService);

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
}
