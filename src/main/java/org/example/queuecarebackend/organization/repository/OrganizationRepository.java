
package org.example.queuecarebackend.organization.repository;

import java.util.UUID;

import org.example.queuecarebackend.common.persistence.DiscoveryQuerySupport;
import org.example.queuecarebackend.common.persistence.RecordStatus;
import org.example.queuecarebackend.organization.entity.Organization;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.UUID;

public interface OrganizationRepository extends JpaRepository<Organization, UUID>,
        JpaSpecificationExecutor<Organization> {

    Page<Organization> findAllByStatus(RecordStatus status, Pageable pageable);

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, UUID id);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, UUID id);

    default Page<Organization> findDiscoverable(
            String keyword,
            RecordStatus status,
            UUID organizationId,
            Pageable pageable) {
        String pattern = DiscoveryQuerySupport.containsPattern(keyword, 150);

        Specification<Organization> specification = (root, query, criteriaBuilder) -> {
            var predicate = criteriaBuilder.conjunction();

            if (status != null) {
                predicate = criteriaBuilder.and(
                        predicate,
                        criteriaBuilder.equal(root.get("status"), status));
            }

            if (organizationId != null) {
                predicate = criteriaBuilder.and(
                        predicate,
                        criteriaBuilder.equal(root.get("id"), organizationId));
            }

            if (pattern != null) {
                predicate = criteriaBuilder.and(
                        predicate,
                        criteriaBuilder.like(
                                criteriaBuilder.lower(root.<String>get("name")),
                                criteriaBuilder.lower(criteriaBuilder.literal(pattern)),
                                '\\'));
            }

            return predicate;
        };

        return findAll(
                specification,
                DiscoveryQuerySupport.withStableNameSort(pageable));
    }
}
