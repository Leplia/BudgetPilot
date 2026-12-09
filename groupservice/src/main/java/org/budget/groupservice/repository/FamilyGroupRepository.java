package org.budget.groupservice.repository;

import org.budget.groupservice.model.FamilyGroup;
import org.budget.groupservice.model.GroupType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface FamilyGroupRepository extends JpaRepository<FamilyGroup, UUID> {

    Optional<FamilyGroup> findByInviteCode(String inviteCode);

    boolean existsByInviteCode(String inviteCode);

    Optional<FamilyGroup> findByOwnerIdAndType(UUID ownerId, GroupType type);
}
