package com.jiuze.repair.audit.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name = "audit_events")
public class AuditEvent {

    @Id private UUID id;

    @Column(name = "actor_user_id", nullable = true)
    private UUID actorUserId;

    @Column(name = "actor_name", nullable = true, length = 80)
    private String actorName;

    @Column(name = "action", nullable = false, length = 80)
    private String action;

    @Column(name = "target_type", nullable = false, length = 40)
    private String targetType;

    @Column(name = "target_id", nullable = true, length = 120)
    private String targetId;

    @Enumerated(EnumType.STRING)
    @Column(name = "outcome", nullable = false, length = 16)
    private AuditOutcome outcome;

    @Column(name = "request_id", nullable = true, length = 100)
    private String requestId;

    @Column(name = "summary", nullable = true, columnDefinition = "text")
    private String summary;

    @Column(name = "occurred_at", nullable = false)
    private OffsetDateTime occurredAt;

    protected AuditEvent() {}

    public AuditEvent(
            UUID actorUserId,
            String actorName,
            String action,
            String targetType,
            String targetId,
            AuditOutcome outcome,
            String requestId,
            String summary,
            OffsetDateTime occurredAt) {
        this.id = UUID.randomUUID();
        this.actorUserId = actorUserId;
        this.actorName = actorName;
        this.action = action;
        this.targetType = targetType;
        this.targetId = targetId;
        this.outcome = outcome;
        this.requestId = requestId;
        this.summary = summary;
        this.occurredAt = occurredAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getActorUserId() {
        return actorUserId;
    }

    public String getActorName() {
        return actorName;
    }

    public String getAction() {
        return action;
    }

    public String getTargetType() {
        return targetType;
    }

    public String getTargetId() {
        return targetId;
    }

    public AuditOutcome getOutcome() {
        return outcome;
    }

    public String getRequestId() {
        return requestId;
    }

    public String getSummary() {
        return summary;
    }

    public OffsetDateTime getOccurredAt() {
        return occurredAt;
    }
}
