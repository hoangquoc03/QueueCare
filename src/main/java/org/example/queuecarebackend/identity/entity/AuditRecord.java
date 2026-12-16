package org.example.queuecarebackend.identity.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import org.example.queuecarebackend.common.persistence.AuditableEntity;

import java.util.UUID;

@Entity
@Table(name = "security_audit_records")
public class AuditRecord extends AuditableEntity {
    @Column(name = "actor_user_id")
    private UUID actorUserId;

    @Column(nullable = false, length = 100)
    private String action;

    @Column(name = "resource_type", nullable = false, length = 100)
    private String resourceType;

    @Column(name = "resource_id", length = 100)
    private String resourceId;

    @Column(nullable = false, length = 32)
    private String result;

    @Column(name = "organization_id")
    private UUID organizationId;

    @Column(name = "facility_id")
    private UUID facilityId;

    @Column(name = "correlation_id", length = 100)
    private String correlationId;

    protected AuditRecord() {
    }

    public AuditRecord(UUID actorUserId, String action, String resourceType, String resourceId,
                       String result, UUID organizationId, UUID facilityId, String correlationId) {
        this.actorUserId = actorUserId;
        this.action = action;
        this.resourceType = resourceType;
        this.resourceId = resourceId;
        this.result = result;
        this.organizationId = organizationId;
        this.facilityId = facilityId;
        this.correlationId = correlationId;
    }
}
