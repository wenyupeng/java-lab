package com.jiuze.repair.audit.service;

import com.jiuze.repair.audit.api.AuditEventView;
import com.jiuze.repair.audit.domain.AuditEvent;
import com.jiuze.repair.audit.domain.AuditOutcome;
import com.jiuze.repair.audit.repository.AuditEventRepository;
import com.jiuze.repair.auth.security.AuthorizationService;
import com.jiuze.repair.auth.security.CurrentUserPrincipal;
import com.jiuze.repair.repair.api.PagedResponse;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;

@Service
@Transactional(readOnly = true)
public class AuditQueryService {
    private final AuditEventRepository audits;
    private final AuthorizationService authorization;

    public AuditQueryService(AuditEventRepository audits, AuthorizationService authorization) {
        this.audits = audits;
        this.authorization = authorization;
    }

    public PagedResponse<AuditEventView> search(CurrentUserPrincipal principal, String action, AuditOutcome outcome,
                                                String actor, OffsetDateTime from, OffsetDateTime to, int page, int size) {
        authorization.require(principal, "audit:read");
        Specification<AuditEvent> specification = (root, query, cb)
                -> cb.conjunction();

        if (action != null && !action.isBlank()) {
            specification = specification.and((root, query, cb)
                    -> cb.equal(root.get("action"), action.trim()));
        }
        if (outcome != null) {
            specification = specification.and((root, query, cb)
                    -> cb.equal(root.get("outcome"), outcome));
        }
        if (actor != null && !actor.isBlank()) {
            String pattern = "%" + actor.trim().toLowerCase() + "%";
            specification = specification.and((root, query, cb)
                    -> cb.like(cb.lower(root.get("actorName")), pattern));
        }
        if (from != null) {
            specification = specification.and((root, query, cb)
                    -> cb.greaterThanOrEqualTo(root.get("occurredAt"), from));
        }
        if (to != null) {
            specification = specification.and((root, query, cb)
                    -> cb.lessThanOrEqualTo(root.get("occurredAt"), to));
        }
        return PagedResponse.from(audits.findAll(specification, PageRequest.of(Math.max(page, 0),
                        Math.min(Math.max(size, 1), 100), Sort.by(Sort.Direction.DESC, "occurredAt")))
                .map(this::toView));
    }

    private AuditEventView toView(AuditEvent event) {
        return new AuditEventView(event.getId(), event.getActorUserId(), event.getActorName(), event.getAction(),
                event.getTargetType(), event.getTargetId(), event.getOutcome(), event.getRequestId(), event.getSummary(), event.getOccurredAt());
    }

}
