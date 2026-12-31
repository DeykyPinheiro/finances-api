package com.finances.obligation.application;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.finance.api.OperationLookup;
import com.finances.obligation.domain.Obligation;
import com.finances.obligation.domain.ObligationDirection;
import com.finances.obligation.domain.ObligationException;
import com.finances.obligation.domain.ObligationRepository;
import com.finances.obligation.domain.ObligationStatus;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class Obligations {

  /** Comando para registrar uma nova obrigação financeira. */
  public record NewObligation(
      ObligationDirection direction,
      String description,
      UUID originOperationId,
      LocalDate accrualDate,
      LocalDate dueDate,
      Money originalAmount,
      String idempotencyKey) {}

  /** Filtros de consulta de obrigações por período de vencimento. */
  public record DuePeriodQuery(
      LocalDate from,
      LocalDate to,
      ObligationDirection direction,
      ObligationStatus status,
      LocalDate referenceDate) {}

  private final ObligationRepository repository;
  private final OperationLookup operationLookup;

  public Obligations(ObligationRepository repository, OperationLookup operationLookup) {
    this.repository = repository;
    this.operationLookup = operationLookup;
  }

  public Obligation create(FinancialEntityId entityId, NewObligation command) {
    Objects.requireNonNull(command, "command");
    var existing = repository.findByIdempotencyKey(entityId, command.idempotencyKey());
    if (existing.isPresent()) {
      return requireSameRequest(existing.get(), command);
    }
    if (command.originOperationId() != null
        && !operationLookup.exists(entityId, command.originOperationId())) {
      throw new ObligationException("Failed to find origin operation in financial entity");
    }
    Obligation obligation =
        Obligation.create(
            new Obligation.Metadata(
                UUID.randomUUID(),
                entityId,
                command.direction(),
                command.description(),
                command.originOperationId(),
                command.accrualDate(),
                command.dueDate()),
            command.originalAmount(),
            command.idempotencyKey());
    return repository.save(obligation);
  }

  public Obligation cancel(FinancialEntityId entityId, UUID id, String reason) {
    Obligation obligation = require(entityId, id);
    return repository.save(obligation.cancel(Instant.now(), reason));
  }

  @Transactional(readOnly = true)
  public Optional<Obligation> find(FinancialEntityId entityId, UUID id) {
    return repository.findById(entityId, id);
  }

  @Transactional(readOnly = true)
  public List<Obligation> listByDuePeriod(FinancialEntityId entityId, DuePeriodQuery query) {
    Objects.requireNonNull(query, "query");
    if (query.from() == null || query.to() == null || query.from().isAfter(query.to())) {
      throw new ObligationException("Failed to validate obligation due period range");
    }
    if (query.status() != null && query.referenceDate() == null) {
      throw new ObligationException("Failed to validate reference date for status filter");
    }
    return repository.findByDuePeriod(entityId, query.from(), query.to()).stream()
        .filter(o -> query.direction() == null || o.direction() == query.direction())
        .filter(o -> query.status() == null || o.statusAt(query.referenceDate()) == query.status())
        .toList();
  }

  private Obligation require(FinancialEntityId entityId, UUID id) {
    return repository
        .findById(entityId, id)
        .orElseThrow(() -> new ObligationException("Failed to find obligation"));
  }

  private static Obligation requireSameRequest(Obligation existing, NewObligation command) {
    boolean same =
        existing.direction() == command.direction()
            && existing.description().equals(command.description())
            && Objects.equals(
                existing.originOperationId().orElse(null), command.originOperationId())
            && existing.accrualDate().equals(command.accrualDate())
            && existing.dueDate().equals(command.dueDate())
            && existing.originalAmount().equals(command.originalAmount());
    if (!same) {
      throw new ObligationException("Failed to reuse idempotency key with a different request");
    }
    return existing;
  }
}
