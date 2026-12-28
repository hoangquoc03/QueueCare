package org.example.queuecarebackend.doctor.repository;

import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Join;
import org.example.queuecarebackend.common.persistence.DiscoveryQuerySupport;
import org.example.queuecarebackend.common.persistence.RecordStatus;
import org.example.queuecarebackend.doctor.entity.Doctor;
import org.example.queuecarebackend.doctor.entity.DoctorFacility;
import org.example.queuecarebackend.doctor.entity.DoctorSpecialty;
import org.example.queuecarebackend.facility.entity.Facility;
import org.example.queuecarebackend.organization.entity.Organization;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import java.util.UUID;

public interface DoctorRepository extends JpaRepository<Doctor, UUID>,
        JpaSpecificationExecutor<Doctor> {
    boolean existsByDoctorCodeIgnoreCase(String doctorCode);
    boolean existsByDoctorCodeIgnoreCaseAndIdNot(String doctorCode, UUID id);
    boolean existsByAccountId(UUID accountId);
    java.util.Optional<Doctor> findByAccountId(UUID accountId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select doctor from Doctor doctor where doctor.id = :id")
    java.util.Optional<Doctor> findByIdForUpdate(@Param("id") UUID id);

    default Page<Doctor> findForAdministration(
            UUID organizationScopeId,
            UUID facilityScopeId,
            UUID facilityFilterId,
            UUID specialtyId,
            RecordStatus status,
            String keyword,
            Pageable pageable
    ) {
        String pattern = DiscoveryQuerySupport.containsPattern(keyword, 150);
        Specification<Doctor> specification = (root, query, cb) -> {
            query.distinct(true);
            var predicate = cb.conjunction();
            if (status != null) {
                predicate = cb.and(predicate, cb.equal(root.get("status"), status));
            }
            if (pattern != null) {
                var nameMatch = cb.like(cb.lower(root.get("fullName")), cb.lower(cb.literal(pattern)), '\\');
                var codeMatch = cb.like(cb.lower(root.get("doctorCode")), cb.lower(cb.literal(pattern)), '\\');
                predicate = cb.and(predicate, cb.or(nameMatch, codeMatch));
            }
            if (facilityFilterId != null || organizationScopeId != null || facilityScopeId != null) {
                var assignmentQuery = query.subquery(UUID.class);
                var assignment = assignmentQuery.from(DoctorFacility.class);
                Join<DoctorFacility, Facility> facility = assignment.join("facility", JoinType.INNER);
                Join<Facility, Organization> organization = facility.join("organization", JoinType.INNER);
                assignmentQuery.select(assignment.get("doctor").get("id"));
                var assignmentPredicate = cb.equal(assignment.get("doctor").get("id"), root.get("id"));
                if (facilityFilterId != null) {
                    assignmentPredicate = cb.and(
                            assignmentPredicate,
                            cb.equal(facility.get("id"), facilityFilterId)
                    );
                }
                if (organizationScopeId != null) {
                    assignmentPredicate = cb.and(
                            assignmentPredicate,
                            cb.equal(organization.get("id"), organizationScopeId)
                    );
                }
                if (facilityScopeId != null) {
                    assignmentPredicate = cb.and(
                            assignmentPredicate,
                            cb.equal(facility.get("id"), facilityScopeId)
                    );
                }
                assignmentQuery.where(assignmentPredicate);
                predicate = cb.and(predicate, root.get("id").in(assignmentQuery));
            }
            if (specialtyId != null) {
                var specialtyQuery = query.subquery(UUID.class);
                var doctorSpecialty = specialtyQuery.from(DoctorSpecialty.class);
                specialtyQuery.select(doctorSpecialty.get("doctor").get("id"))
                        .where(
                                cb.equal(doctorSpecialty.get("doctor").get("id"), root.get("id")),
                                cb.equal(doctorSpecialty.get("specialty").get("id"), specialtyId)
                        );
                predicate = cb.and(predicate, root.get("id").in(specialtyQuery));
            }
            return predicate;
        };
        return findAll(specification, pageable);
    }
}
