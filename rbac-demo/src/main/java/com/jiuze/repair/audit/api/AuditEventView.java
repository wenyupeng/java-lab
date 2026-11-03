package com.jiuze.repair.audit.api;

import com.jiuze.repair.audit.domain.AuditOutcome;
import java.time.OffsetDateTime;
import java.util.UUID;

public record AuditEventView(
        UUID id,
        UUID actorUserId,
        String actorName,
        String action,
        String targetType,
        String targetId,
        AuditOutcome outcome,
        String requestId,
        String summary,
        OffsetDateTime occurredAt) {}
