package org.example.queuecarebackend.organization;

import org.example.queuecarebackend.common.exception.DuplicateResourceException;
import org.example.queuecarebackend.common.persistence.RecordStatus;
import org.example.queuecarebackend.facility.repository.FacilityRepository;
import org.example.queuecarebackend.organization.dto.OrganizationRequest;
import org.example.queuecarebackend.organization.entity.Organization;
import org.example.queuecarebackend.organization.repository.OrganizationRepository;
import org.example.queuecarebackend.organization.service.OrganizationService;
import org.example.queuecarebackend.identity.service.AuthorizationService;
import org.example.queuecarebackend.identity.service.AuditService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeEach;
import org.example.queuecarebackend.identity.entity.Account;
import org.example.queuecarebackend.identity.entity.AdminScope;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OrganizationServiceTest {
    private final OrganizationRepository repository = mock(OrganizationRepository.class);
    private final FacilityRepository facilityRepository = mock(FacilityRepository.class);
    private final AuthorizationService authorizationService = mock(AuthorizationService.class);
    private final AuditService auditService = mock(AuditService.class);
    private final OrganizationService service =
            new OrganizationService(repository, facilityRepository, authorizationService, auditService);

    @BeforeEach
    void authenticateSystemAdmin() {
        Account actor = new Account("admin@example.com", "hash", "System", null);
        actor.assignAdminScope(AdminScope.SYSTEM, null, null);
        setId(actor, UUID.randomUUID());
        when(authorizationService.currentAccount()).thenReturn(actor);
    }

    @Test
    void createTrimsValuesAndStartsOrganizationAsActive() {
        when(repository.existsByNameIgnoreCase("QueueCare")).thenReturn(false);
        when(repository.existsByEmailIgnoreCase("contact@queuecare.test")).thenReturn(false);
        when(repository.save(any(Organization.class))).thenAnswer(invocation -> {
            Organization organization = invocation.getArgument(0);
            setId(organization, UUID.randomUUID());
            return organization;
        });

        var result = service.create(new OrganizationRequest(
                " QueueCare ",
                " contact@queuecare.test ",
                " "
        ));

        assertThat(result.name()).isEqualTo("QueueCare");
        assertThat(result.email()).isEqualTo("contact@queuecare.test");
        assertThat(result.phone()).isNull();
        assertThat(result.status()).isEqualTo(RecordStatus.ACTIVE);
    }

    @Test
    void createRejectsDuplicateOrganizationName() {
        when(repository.existsByNameIgnoreCase("QueueCare")).thenReturn(true);

        assertThatThrownBy(() -> service.create(new OrganizationRequest("QueueCare", null, null)))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessage("Tên tổ chức đã tồn tại");
    }

    @Test
    void findAllUsesDiscoverableQueryWithUnmodifiedFilterAndPageable() {
        var pageable = PageRequest.of(1, 10);
        when(repository.findDiscoverable(" NỘI ", null, null, pageable))
                .thenReturn(new PageImpl<>(java.util.List.of(), pageable, 0));

        var result = service.findAll(" NỘI ", null, pageable);

        assertThat(result.content()).isEmpty();
        assertThat(result.page()).isEqualTo(1);
        assertThat(result.size()).isEqualTo(10);
        verify(repository).findDiscoverable(" NỘI ", null, null, pageable);
    }

    private void setId(Object entity, UUID id) {
        try {
            var field = entity.getClass().getSuperclass().getDeclaredField("id");
            field.setAccessible(true);
            field.set(entity, id);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
