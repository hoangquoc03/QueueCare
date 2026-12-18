package org.example.queuecarebackend.identity.service;

import jakarta.servlet.http.HttpServletRequest;
import org.example.queuecarebackend.identity.entity.AuditRecord;
import org.example.queuecarebackend.identity.repository.AuditRecordRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.UUID;

@Service
public class AuditService {
    private final AuditRecordRepository auditRecordRepository;

    public AuditService(AuditRecordRepository auditRecordRepository) {
        this.auditRecordRepository = auditRecordRepository;
    }

    @Transactional
    public void record(UUID actorUserId, String action, String resourceType, String resourceId,
                       String result, UUID organizationId, UUID facilityId) {
        auditRecordRepository.save(createRecord(
                actorUserId,
                action,
                resourceType,
                resourceId,
                result,
                organizationId,
                facilityId
        ));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordLoginFailure(UUID actorUserId, String resourceId,
                                   UUID organizationId, UUID facilityId) {
        auditRecordRepository.save(createRecord(
                actorUserId, "LOGIN", "ACCOUNT", resourceId, "FAILURE", organizationId, facilityId
        ));
    }

    private AuditRecord createRecord(UUID actorUserId, String action, String resourceType, String resourceId,
                                     String result, UUID organizationId, UUID facilityId) {
        return new AuditRecord(
                actorUserId, action, resourceType, resourceId, result, organizationId, facilityId,
                currentCorrelationId()
        );
    }

    private String currentCorrelationId() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (attributes instanceof ServletRequestAttributes servletAttributes) {
            HttpServletRequest request = servletAttributes.getRequest();
            Object value = request.getAttribute("correlationId");
            return value == null ? null : value.toString();
        }
        return null;
    }
}
