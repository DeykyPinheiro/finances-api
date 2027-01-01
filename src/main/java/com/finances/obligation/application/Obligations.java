package com.finances.obligation.application;

import com.finances.FinancialEntityId;
import com.finances.Money;
import com.finances.finance.api.OperationLookup;
import com.finances.obligation.api.ObligationPort;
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
public class Obligations implements ObligationPort {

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

  @Override
  public UUID create(FinancialEntityId entityId, ObligationPort.NewObligation request) {
    Objects.requireNonNull(request, "request");
    var existing = repository.findByIdempotencyKey(entityId, request.idempotencyKey());
    if (existing.isPresent()) {
      Obligation obligation = existing.get();
      boolean sameRequest =
          obligation.id().equals(request.id())
              && obligation.direction().name().equals(request.direction().name())
              && obligation.description().equals(request.description())
              && Objects.equals(
                  obligation.originOperationId().orElse(null), request.originOperationId())
              && obligation.accrualDate().equals(request.accrualDate())
              && obligation.dueDate().equals(request.dueDate())
              && obligation.originalAmount().equals(request.amount());
      if (!sameRequest) {
        throw new ObligationException("Failed to reuse idempotency key with a different request");
      }
      return obligation.id();
    }
    if (repository.findById(entityId, request.id()).isPresent()) {
      throw new ObligationException("Failed to create obligation with duplicated id");
    }
    if (request.originOperationId() != null
        && !operationLookup.exists(entityId, request.originOperationId())) {
      throw new ObligationException("Failed to find origin operation in financial entity");
    }
    Obligation obligation =
        Obligation.create(
            new Obligation.Metadata(
                request.id(),
                entityId,
                ObligationDirection.valueOf(request.direction().name()),
                request.description(),
                request.originOperationId(),
                request.accrualDate(),
                request.dueDate()),
            request.amount(),
            request.idempotencyKey());
    return repository.save(obligation).id();
  }

  @Override
  public void cancelObligation(FinancialEntityId entityId, UUID obligationId, String reason) {
    cancel(entityId, obligationId, reason);
  }

  @Override
  public ObligationPort.SettlementContext settlementContext(
      FinancialEntityId entityId, UUID obligationId) {
    Obligation obligation = requireForUpdate(entityId, obligationId);
    if (obligation.cancellation().isPresent()) {
      throw new ObligationException("Failed to settle a cancelled obligation");
    }
    return settlementContext(obligation);
  }

  @Override
  public ObligationPort.AdjustmentContext adjustmentContext(
      FinancialEntityId entityId, UUID obligationId) {
    Obligation obligation = requireForUpdate(entityId, obligationId);
    if (obligation.cancellation().isPresent()) {
      throw new ObligationException("Failed to adjust a cancelled obligation");
    }
    return new ObligationPort.AdjustmentContext(
        ObligationPort.Direction.valueOf(obligation.direction().name()),
        obligation.currentTotal(),
        obligation.settledAmount(),
        obligation.pendingBalance());
  }

  @Override
  public void recordAdjustment(FinancialEntityId entityId, UUID obligationId, Money delta) {
    Obligation obligation = requireForUpdate(entityId, obligationId);
    repository.save(obligation.applyAdjustment(delta));
  }

  @Override
  @Transactional(readOnly = true)
  public boolean hasUncancelledByOriginOperation(FinancialEntityId entityId, UUID operationId) {
    return repository.hasUncancelledByOriginOperation(entityId, operationId);
  }

  @Override
  @Transactional(readOnly = true)
  public List<ObligationPort.DueItem> dueItems(
      FinancialEntityId entityId, LocalDate from, LocalDate to) {
    if (from == null || to == null || from.isAfter(to)) {
      throw new ObligationException("Failed to validate obligation due period range");
    }
    return repository.findByDuePeriod(entityId, from, to).stream()
        .filter(obligation -> obligation.cancellation().isEmpty())
        .filter(obligation -> obligation.pendingBalance().isPositive())
        .map(
            obligation ->
                new ObligationPort.DueItem(
                    obligation.id(),
                    ObligationPort.Direction.valueOf(obligation.direction().name()),
                    obligation.dueDate(),
                    obligation.pendingBalance()))
        .toList();
  }

  @Override
  public void recordSettlement(
      FinancialEntityId entityId, UUID obligationId, Money amount, LocalDate settlementDate) {
    Obligation obligation = requireForUpdate(entityId, obligationId);
    repository.save(obligation.recordSettlement(amount, settlementDate));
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

  private Obligation requireForUpdate(FinancialEntityId entityId, UUID id) {
    return repository
        .findByIdForUpdate(entityId, id)
        .orElseThrow(() -> new ObligationException("Failed to find obligation"));
  }

  private static ObligationPort.SettlementContext settlementContext(Obligation obligation) {
    return new ObligationPort.SettlementContext(
        ObligationPort.Direction.valueOf(obligation.direction().name()),
        obligation.currentTotal(),
        obligation.pendingBalance());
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
