package com.finances.accounting.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.finances.FinancialEntityId;
import com.finances.Money;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AccountAndJournalDomainTest {

  private final FinancialEntityId entityId = new FinancialEntityId(UUID.randomUUID());

  @Test
  void validatesAccountInvariantsAndTransitions() {
    UUID id = UUID.randomUUID();
    Account synthetic =
        new Account(id, entityId, null, "1", "Ativo", AccountType.ASSET, Nature.DEBIT, false, true);

    assertThat(synthetic.canReceiveEntries()).isFalse();
    synthetic.ensureCanHaveChild(AccountType.ASSET);

    assertThatThrownBy(() -> synthetic.ensureCanHaveChild(AccountType.EXPENSE))
        .isInstanceOf(AccountingException.class);

    Account moved = synthetic.movedTo(UUID.randomUUID());
    assertThat(moved.parentId()).isNotNull();

    Account renamed = synthetic.renamedTo("Ativo Circulante");
    assertThat(renamed.name()).isEqualTo("Ativo Circulante");

    Account deactivated = synthetic.deactivated();
    assertThat(deactivated.active()).isFalse();
    assertThatThrownBy(() -> deactivated.ensureCanHaveChild(AccountType.ASSET))
        .isInstanceOf(AccountingException.class);

    Account analytical =
        new Account(
            UUID.randomUUID(),
            entityId,
            id,
            "1.1",
            "Caixa",
            AccountType.ASSET,
            Nature.DEBIT,
            true,
            true);
    assertThat(analytical.canReceiveEntries()).isTrue();
    assertThat(analytical.deactivated().canReceiveEntries()).isFalse();
    assertThatThrownBy(() -> analytical.ensureCanHaveChild(AccountType.ASSET))
        .isInstanceOf(AccountingException.class);

    assertThat(AccountType.LIABILITY.defaultNature()).isEqualTo(Nature.CREDIT);
    assertThat(Side.DEBIT.opposite()).isEqualTo(Side.CREDIT);
    assertThat(Side.CREDIT.opposite()).isEqualTo(Side.DEBIT);
  }

  @Test
  void rejectsInvalidAccountCodeNameOrSelfParent() {
    UUID id = UUID.randomUUID();

    assertThatThrownBy(
            () ->
                new Account(
                    id,
                    entityId,
                    null,
                    "abc",
                    "Caixa",
                    AccountType.ASSET,
                    Nature.DEBIT,
                    true,
                    true))
        .isInstanceOf(AccountingException.class);
    assertThatThrownBy(
            () ->
                new Account(
                    id, entityId, null, null, "Caixa", AccountType.ASSET, Nature.DEBIT, true, true))
        .isInstanceOf(AccountingException.class);
    assertThatThrownBy(
            () ->
                new Account(
                    id,
                    entityId,
                    null,
                    "1.".repeat(21) + "1",
                    "Caixa",
                    AccountType.ASSET,
                    Nature.DEBIT,
                    true,
                    true))
        .isInstanceOf(AccountingException.class);
    assertThatThrownBy(
            () ->
                new Account(
                    id, entityId, null, "", "Caixa", AccountType.ASSET, Nature.DEBIT, true, true))
        .isInstanceOf(AccountingException.class);
    assertThatThrownBy(
            () ->
                new Account(
                    id, entityId, null, ".1", "Caixa", AccountType.ASSET, Nature.DEBIT, true, true))
        .isInstanceOf(AccountingException.class);
    assertThatThrownBy(
            () ->
                new Account(
                    id, entityId, null, "1.", "Caixa", AccountType.ASSET, Nature.DEBIT, true, true))
        .isInstanceOf(AccountingException.class);
    assertThatThrownBy(
            () ->
                new Account(
                    id,
                    entityId,
                    null,
                    "1..2",
                    "Caixa",
                    AccountType.ASSET,
                    Nature.DEBIT,
                    true,
                    true))
        .isInstanceOf(AccountingException.class);
    assertThatThrownBy(
            () ->
                new Account(
                    id, entityId, null, "1.1", " ", AccountType.ASSET, Nature.DEBIT, true, true))
        .isInstanceOf(AccountingException.class);
    assertThatThrownBy(
            () ->
                new Account(
                    id, entityId, null, "1.1", null, AccountType.ASSET, Nature.DEBIT, true, true))
        .isInstanceOf(AccountingException.class);
    assertThatThrownBy(
            () ->
                new Account(
                    id,
                    entityId,
                    null,
                    "1.1",
                    "a".repeat(121),
                    AccountType.ASSET,
                    Nature.DEBIT,
                    true,
                    true))
        .isInstanceOf(AccountingException.class);
    assertThatThrownBy(
            () ->
                new Account(
                    id, entityId, id, "1.1", "Caixa", AccountType.ASSET, Nature.DEBIT, true, true))
        .isInstanceOf(AccountingException.class);
  }

  @Test
  void validatesJournalEntryAndReversal() {
    UUID debitId = UUID.randomUUID();
    UUID creditId = UUID.randomUUID();
    LocalDate date = LocalDate.of(2026, 12, 29);
    Instant postedAt = Instant.parse("2026-12-29T12:00:00Z");

    assertThatThrownBy(() -> new JournalLine(debitId, Side.DEBIT, Money.brl("0.00")))
        .isInstanceOf(AccountingException.class);

    JournalLine debit = new JournalLine(debitId, Side.DEBIT, Money.brl("50.00"));
    JournalLine credit = new JournalLine(creditId, Side.CREDIT, Money.brl("50.00"));

    assertThatThrownBy(
            () -> JournalEntry.post(entityId, date, postedAt, "Um", "k1", List.of(debit)))
        .isInstanceOf(AccountingException.class);
    assertThatThrownBy(
            () ->
                JournalEntry.post(
                    entityId,
                    date,
                    postedAt,
                    "Desbalanceado",
                    "k1",
                    List.of(debit, new JournalLine(creditId, Side.CREDIT, Money.brl("40.00")))))
        .isInstanceOf(AccountingException.class);
    assertThatThrownBy(
            () -> JournalEntry.post(entityId, date, postedAt, " ", "k1", List.of(debit, credit)))
        .isInstanceOf(AccountingException.class);
    assertThatThrownBy(
            () -> JournalEntry.post(entityId, date, postedAt, null, "k1", List.of(debit, credit)))
        .isInstanceOf(AccountingException.class);

    JournalEntry entry =
        JournalEntry.post(entityId, date, postedAt, "Compra", "k1", List.of(debit, credit));
    assertThat(entry.postedAt()).isEqualTo(postedAt);
    assertThat(entry.idempotencyKey()).isEqualTo("k1");
    assertThat(entry.reversalOf()).isEmpty();

    JournalEntry reversal =
        entry.reverse(date.plusDays(1), postedAt.plusSeconds(60), "Estorno", "k2");
    assertThat(reversal.reversalOf()).contains(entry.id());
    assertThat(reversal.lines())
        .containsExactly(
            new JournalLine(debitId, Side.CREDIT, Money.brl("50.00")),
            new JournalLine(creditId, Side.DEBIT, Money.brl("50.00")));
  }
}
