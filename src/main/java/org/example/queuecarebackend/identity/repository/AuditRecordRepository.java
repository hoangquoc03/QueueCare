package org.example.queuecarebackend.identity.repository;

import org.example.queuecarebackend.identity.entity.AuditRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface AuditRecordRepository extends JpaRepository<AuditRecord, UUID> {
}
