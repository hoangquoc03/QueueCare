package org.example.queuecarebackend.specialty.repository;

import jakarta.persistence.criteria.Predicate;
import org.example.queuecarebackend.common.persistence.DiscoveryQuerySupport;
import org.example.queuecarebackend.common.persistence.RecordStatus;
import org.example.queuecarebackend.specialty.entity.Specialty;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.domain.Specification;

import java.util.UUID;

public interface SpecialtyRepository extends JpaRepository<Specialty, UUID>,
        JpaSpecificationExecutor<Specialty> {
    boolean existsByCodeIgnoreCase(String code);
    boolean existsByCodeIgnoreCaseAndIdNot(String code, UUID id);
    boolean existsByNameIgnoreCase(String name);
    boolean existsByNameIgnoreCaseAndIdNot(String name, UUID id);
    Page<Specialty> findAllByStatus(RecordStatus status, Pageable pageable);

    default Page<Specialty> findDiscoverable(String keyword, Pageable pageable) {
        String pattern = DiscoveryQuerySupport.containsPattern(keyword, 150);
        Specification<Specialty> specification = (root, query, criteriaBuilder) -> {
            Predicate predicate = criteriaBuilder.equal(root.get("status"), RecordStatus.ACTIVE);
            if (pattern != null) {
                Predicate nameMatch = criteriaBuilder.like(
                        criteriaBuilder.lower(root.<String>get("name")),
                        criteriaBuilder.lower(criteriaBuilder.literal(pattern)),
                        '\\'
                );
                Predicate codeMatch = criteriaBuilder.like(
                        criteriaBuilder.lower(root.<String>get("code")),
                        criteriaBuilder.lower(criteriaBuilder.literal(pattern)),
                        '\\'
                );
                predicate = criteriaBuilder.and(predicate, criteriaBuilder.or(nameMatch, codeMatch));
            }
            return predicate;
        };
        return findAll(specification, DiscoveryQuerySupport.withStableNameSort(pageable));
    }
}
