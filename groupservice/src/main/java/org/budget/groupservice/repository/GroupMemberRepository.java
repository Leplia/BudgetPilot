package org.budget.groupservice.repository;

import org.budget.groupservice.model.GroupMember;
import org.budget.groupservice.model.GroupType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GroupMemberRepository extends JpaRepository<GroupMember, UUID> {

    List<GroupMember> findAllByUserId(UUID userId);

    /** Сколько мест в лимите групп занято: личный счёт и архивные группы не считаются. */
    long countByUserIdAndFamilyGroup_TypeAndFamilyGroup_ArchivedFalse(UUID userId, GroupType type);

    Optional<GroupMember> findByFamilyGroup_IdAndUserId(UUID groupId, UUID userId);
}
