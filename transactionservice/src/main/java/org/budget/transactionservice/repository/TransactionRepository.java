package org.budget.transactionservice.repository;

import org.budget.transactionservice.model.Transaction;
import org.budget.transactionservice.model.TransactionType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface TransactionRepository extends JpaRepository<Transaction, UUID>, JpaSpecificationExecutor<Transaction> {

    /** Суммы доходов и расходов группы за всё время (для баланса). */
    @Query("""
            select new org.budget.transactionservice.repository.TypeSum(t.type, sum(t.amount))
            from Transaction t where t.groupId = :groupId group by t.type""")
    List<TypeSum> sumByTypeAllTime(@Param("groupId") UUID groupId);

    @Query("""
            select new org.budget.transactionservice.repository.TypeSum(t.type, sum(t.amount))
            from Transaction t
            where t.groupId = :groupId and t.date >= :from and t.date < :to
            group by t.type""")
    List<TypeSum> sumByTypeBetween(@Param("groupId") UUID groupId, @Param("from") Instant from, @Param("to") Instant to);

    @Query("""
            select new org.budget.transactionservice.repository.CategorySum(t.categoryId, sum(t.amount))
            from Transaction t
            where t.groupId = :groupId and t.type = :type and t.date >= :from and t.date < :to
            group by t.categoryId""")
    List<CategorySum> sumByCategoryBetween(@Param("groupId") UUID groupId, @Param("type") TransactionType type,
                                           @Param("from") Instant from, @Param("to") Instant to);

    @Query("""
            select new org.budget.transactionservice.repository.AuthorSum(t.authorId, sum(t.amount))
            from Transaction t
            where t.groupId = :groupId and t.type = :type and t.date >= :from and t.date < :to
            group by t.authorId""")
    List<AuthorSum> sumByAuthorBetween(@Param("groupId") UUID groupId, @Param("type") TransactionType type,
                                       @Param("from") Instant from, @Param("to") Instant to);

    @Query("""
            select new org.budget.transactionservice.repository.DatedAmount(t.date, t.type, t.amount)
            from Transaction t
            where t.groupId = :groupId and t.date >= :from and t.date < :to""")
    List<DatedAmount> amountsBetween(@Param("groupId") UUID groupId, @Param("from") Instant from, @Param("to") Instant to);

    List<Transaction> findByGroupIdIn(Collection<UUID> groupIds, Pageable pageable);

    /** group.deleted: удалить все операции группы. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from Transaction t where t.groupId = :groupId")
    int deleteAllByGroupId(@Param("groupId") UUID groupId);

    @Query("select distinct t.groupId from Transaction t where t.authorId = :userId")
    List<UUID> findGroupIdsByAuthor(@Param("userId") UUID userId);
}
