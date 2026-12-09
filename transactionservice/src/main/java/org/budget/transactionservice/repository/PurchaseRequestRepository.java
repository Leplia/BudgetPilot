package org.budget.transactionservice.repository;

import jakarta.persistence.LockModeType;
import org.budget.transactionservice.model.PurchaseRequest;
import org.budget.transactionservice.model.RequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PurchaseRequestRepository extends JpaRepository<PurchaseRequest, UUID>,
        JpaSpecificationExecutor<PurchaseRequest> {

    /** Блокирует строку, чтобы два взрослых не одобрили один запрос одновременно. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from PurchaseRequest r where r.id = :id")
    Optional<PurchaseRequest> findByIdForUpdate(@Param("id") UUID id);

    @Query("""
            select coalesce(sum(r.amount), 0) from PurchaseRequest r
            where r.groupId = :groupId and r.authorId = :authorId and r.status = :status
              and r.reviewedAt >= :from and r.reviewedAt < :to""")
    BigDecimal sumReviewedBetween(@Param("groupId") UUID groupId, @Param("authorId") UUID authorId,
                                  @Param("status") RequestStatus status,
                                  @Param("from") Instant from, @Param("to") Instant to);

    /** group.deleted: удалить все запросы группы. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from PurchaseRequest r where r.groupId = :groupId")
    int deleteAllByGroupId(@Param("groupId") UUID groupId);

    /** group.member.removed: отменить (удалить) запросы ушедшего участника в нужном статусе. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from PurchaseRequest r where r.groupId = :groupId and r.authorId = :authorId and r.status = :status")
    int deleteByGroupAndAuthorAndStatus(@Param("groupId") UUID groupId, @Param("authorId") UUID authorId,
                                        @Param("status") RequestStatus status);

    @Query("select distinct r.groupId from PurchaseRequest r where r.authorId = :userId")
    List<UUID> findGroupIdsByAuthor(@Param("userId") UUID userId);
}
