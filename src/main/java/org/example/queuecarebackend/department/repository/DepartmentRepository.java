package org.example.queuecarebackend.department.repository;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import org.example.queuecarebackend.common.persistence.DiscoveryQuerySupport;
import org.example.queuecarebackend.common.persistence.RecordStatus;
import org.example.queuecarebackend.department.entity.Department;
import org.example.queuecarebackend.facility.entity.Facility;
import org.example.queuecarebackend.organization.entity.Organization;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Objects;
import java.util.UUID;

public interface DepartmentRepository extends JpaRepository<Department, UUID>,
        JpaSpecificationExecutor<Department> {
    boolean existsByFacilityIdAndNameIgnoreCase(UUID facilityId, String name);

    boolean existsByFacilityIdAndNameIgnoreCaseAndIdNot(UUID facilityId, String name, UUID id);

    Page<Department> findAllByFacilityId(UUID facilityId, Pageable pageable);
    Page<Department> findAllByStatus(org.example.queuecarebackend.common.persistence.RecordStatus status, Pageable pageable);
    Page<Department> findAllByFacilityIdAndStatus(UUID facilityId,
                                                   org.example.queuecarebackend.common.persistence.RecordStatus status,
                                                   Pageable pageable);

    default Page<Department> findForAdministration(
            UUID organizationScopeId,
            UUID facilityScopeId,
            UUID facilityFilterId,
            RecordStatus status,
            String keyword,
            Pageable pageable
    ) {
        String namePattern = DiscoveryQuerySupport.containsPattern(keyword, 150);
        Specification<Department> specification = (root, query, criteriaBuilder) -> {
            Join<Department, Facility> facility = root.join("facility", JoinType.INNER);
            Join<Facility, Organization> organization = facility.join(
                    "organization",
                    JoinType.INNER
            );
            var predicate = criteriaBuilder.conjunction();

            if (organizationScopeId != null) {
                predicate = criteriaBuilder.and(
                        predicate,
                        criteriaBuilder.equal(organization.get("id"), organizationScopeId)
                );
            }
            if (facilityScopeId != null) {
                predicate = criteriaBuilder.and(
                        predicate,
                        criteriaBuilder.equal(facility.get("id"), facilityScopeId)
                );
            }
            if (facilityFilterId != null) {
                predicate = criteriaBuilder.and(
                        predicate,
                        criteriaBuilder.equal(facility.get("id"), facilityFilterId)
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
            return predicate;
        };

        return findAll(specification, DiscoveryQuerySupport.withStableNameSort(pageable));
    }

    default Page<Department> findDiscoverable(String keyword, Pageable pageable) {
        return findDiscoverable(null, keyword, pageable);
    }

    default Page<Department> findDiscoverableByFacilityId(UUID facilityId, String keyword, Pageable pageable) {
        return findDiscoverable(Objects.requireNonNull(facilityId, "facilityId"), keyword, pageable);
    }

    private Page<Department> findDiscoverable(UUID facilityId, String keyword, Pageable pageable) {
        String namePattern = DiscoveryQuerySupport.containsPattern(keyword, 150);
        Specification<Department> specification = (root, query, criteriaBuilder) -> {
            Join<Department, Facility> facility = root.join("facility", JoinType.INNER);
            Join<Facility, Organization> organization = facility.join("organization", JoinType.INNER);
            var predicate = criteriaBuilder.and(
                    criteriaBuilder.equal(root.get("status"), RecordStatus.ACTIVE),
                    criteriaBuilder.equal(facility.get("status"), RecordStatus.ACTIVE),
                    criteriaBuilder.equal(organization.get("status"), RecordStatus.ACTIVE)
            );
            if (facilityId != null) {
                predicate = criteriaBuilder.and(
                        predicate,
                        criteriaBuilder.equal(facility.get("id"), facilityId)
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
            return predicate;
        };
        return findAll(specification, DiscoveryQuerySupport.withStableNameSort(pageable));
    }
}
