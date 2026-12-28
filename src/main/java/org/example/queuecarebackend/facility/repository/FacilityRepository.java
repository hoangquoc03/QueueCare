package org.example.queuecarebackend.facility.repository;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import org.example.queuecarebackend.common.persistence.DiscoveryQuerySupport;
import org.example.queuecarebackend.common.persistence.RecordStatus;
import org.example.queuecarebackend.facility.entity.Facility;
import org.example.queuecarebackend.organization.entity.Organization;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Objects;
import java.util.UUID;

public interface FacilityRepository extends JpaRepository<Facility, UUID>,
        JpaSpecificationExecutor<Facility> {
    boolean existsByOrganizationIdAndNameIgnoreCase(UUID organizationId, String name);

    boolean existsByOrganizationIdAndNameIgnoreCaseAndIdNot(
            UUID organizationId,
            String name,
            UUID id
    );

    Page<Facility> findAllByOrganizationId(UUID organizationId, Pageable pageable);
    Page<Facility> findAllByStatus(org.example.queuecarebackend.common.persistence.RecordStatus status, Pageable pageable);
    Page<Facility> findAllByOrganizationIdAndStatus(UUID organizationId,
                                                      org.example.queuecarebackend.common.persistence.RecordStatus status,
                                                      Pageable pageable);

    default Page<Facility> findForAdministration(
            UUID organizationId,
            UUID facilityId,
            RecordStatus status,
            String keyword,
            String address,
            Pageable pageable
    ) {
        String namePattern = DiscoveryQuerySupport.containsPattern(keyword, 150);
        String addressPattern = DiscoveryQuerySupport.containsPattern(address, 500);
        Specification<Facility> specification = (root, query, criteriaBuilder) -> {
            Join<Facility, Organization> organization = root.join("organization", JoinType.INNER);
            var predicate = criteriaBuilder.conjunction();

            if (organizationId != null) {
                predicate = criteriaBuilder.and(
                        predicate,
                        criteriaBuilder.equal(organization.get("id"), organizationId)
                );
            }
            if (facilityId != null) {
                predicate = criteriaBuilder.and(
                        predicate,
                        criteriaBuilder.equal(root.get("id"), facilityId)
                );
            }
            if (status != null) {
                predicate = criteriaBuilder.and(
                        predicate,
                        criteriaBuilder.equal(root.get("status"), status)
                );
            }
            if (namePattern != null) {
                predicate = criteriaBuilder.and(
                        predicate,
                        criteriaBuilder.like(
                                criteriaBuilder.lower(root.<String>get("name")),
                                criteriaBuilder.lower(criteriaBuilder.literal(namePattern)),
                                '\\'
                        )
                );
            }
            if (addressPattern != null) {
                predicate = criteriaBuilder.and(
                        predicate,
                        criteriaBuilder.like(
                                criteriaBuilder.lower(root.<String>get("address")),
                                criteriaBuilder.lower(criteriaBuilder.literal(addressPattern)),
                                '\\'
                        )
                );
            }
            return predicate;
        };

        return findAll(specification, DiscoveryQuerySupport.withStableNameSort(pageable));
    }

    default Page<Facility> findDiscoverable(String keyword, String address, Pageable pageable) {
        return findDiscoverable(null, keyword, address, pageable);
    }

    default Page<Facility> findDiscoverableByOrganizationId(
            UUID organizationId,
            String keyword,
            String address,
            Pageable pageable
    ) {
        return findDiscoverable(Objects.requireNonNull(organizationId, "organizationId"),
                keyword, address, pageable);
    }

    private Page<Facility> findDiscoverable(
            UUID organizationId,
            String keyword,
            String address,
            Pageable pageable
    ) {
        String namePattern = DiscoveryQuerySupport.containsPattern(keyword, 150);
        String addressPattern = DiscoveryQuerySupport.containsPattern(address, 500);
        Specification<Facility> specification = (root, query, criteriaBuilder) -> {
            Join<Facility, Organization> organization = root.join("organization", JoinType.INNER);
            var predicate = criteriaBuilder.and(
                    criteriaBuilder.equal(root.get("status"), RecordStatus.ACTIVE),
                    criteriaBuilder.equal(organization.get("status"), RecordStatus.ACTIVE)
            );
            if (organizationId != null) {
                predicate = criteriaBuilder.and(
                        predicate,
                        criteriaBuilder.equal(organization.get("id"), organizationId)
                );
            }
            if (namePattern != null) {
                predicate = criteriaBuilder.and(
                        predicate,
                        criteriaBuilder.like(
                                criteriaBuilder.lower(root.<String>get("name")),
                                criteriaBuilder.lower(criteriaBuilder.literal(namePattern)),
                                '\\'
                        )
                );
            }
            if (addressPattern != null) {
                predicate = criteriaBuilder.and(
                        predicate,
                        criteriaBuilder.like(
                                criteriaBuilder.lower(root.<String>get("address")),
                                criteriaBuilder.lower(criteriaBuilder.literal(addressPattern)),
                                '\\'
                        )
                );
            }
            return predicate;
        };
        return findAll(specification, DiscoveryQuerySupport.withStableNameSort(pageable));
    }
}
