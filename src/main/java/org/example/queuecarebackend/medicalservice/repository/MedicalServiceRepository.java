package org.example.queuecarebackend.medicalservice.repository;

import jakarta.persistence.criteria.Predicate;
import org.example.queuecarebackend.common.persistence.DiscoveryQuerySupport;
import org.example.queuecarebackend.common.persistence.RecordStatus;
import org.example.queuecarebackend.medicalservice.entity.MedicalService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.domain.Specification;

import java.util.UUID;

public interface MedicalServiceRepository extends JpaRepository<MedicalService, UUID>,
        JpaSpecificationExecutor<MedicalService> {
    boolean existsByCodeIgnoreCase(String code);
    boolean existsByCodeIgnoreCaseAndIdNot(String code, UUID id);
    Page<MedicalService> findAllByStatus(RecordStatus status, Pageable pageable);

    default Page<MedicalService> findDiscoverable(String keyword, Pageable pageable) {
        String pattern = DiscoveryQuerySupport.containsPattern(keyword, 150);
        Specification<MedicalService> specification = (root, query, criteriaBuilder) -> {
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
