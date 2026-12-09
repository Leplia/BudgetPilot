package org.budget.transactionservice.repository;

import org.budget.transactionservice.model.PlannedTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface PlannedTransactionRepository extends JpaRepository<PlannedTransaction, UUID> {

    List<PlannedTransaction> findByGroupIdOrderByNextDateAsc(UUID groupId);

    List<PlannedTransaction> findByGroupIdInOrderByNextDateAsc(Collection<UUID> groupIds);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from PlannedTransaction p where p.groupId = :groupId")
    int deleteAllByGroupId(@Param("groupId") UUID groupId);
}
