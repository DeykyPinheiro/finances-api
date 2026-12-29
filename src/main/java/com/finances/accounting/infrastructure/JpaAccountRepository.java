package com.finances.accounting.infrastructure;
import com.finances.FinancialEntityId;
import com.finances.accounting.domain.Account;
import com.finances.accounting.domain.AccountRepository;
import jakarta.persistence.EntityManager;
import java.util.List;
import org.springframework.stereotype.Repository;

@Repository
class JpaAccountRepository implements AccountRepository {

    private final EntityManager entityManager;

    JpaAccountRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    public void lockChart(FinancialEntityId entityId) {
        entityManager.createNativeQuery("select 1 from pg_advisory_xact_lock(hashtext(?1))")
                .setParameter(1, entityId.value().toString())
                .getSingleResult();
    }

    @Override
    public List<Account> findAll(FinancialEntityId entityId) {
        return entityManager
                .createQuery("from AccountJpaEntity a where a.financialEntityId = :entity", AccountJpaEntity.class)
                .setParameter("entity", entityId.value())
                .getResultList().stream()
                .map(AccountJpaEntity::toDomain)
                .toList();
    }

    @Override
    public void save(Account account) {
        entityManager.merge(AccountJpaEntity.from(account));
    }
}
