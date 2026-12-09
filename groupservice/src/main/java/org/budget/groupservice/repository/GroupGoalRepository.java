package org.budget.groupservice.repository;

import org.budget.groupservice.model.GroupGoal;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface GroupGoalRepository extends JpaRepository<GroupGoal, UUID> {

    Optional<GroupGoal> findByIdAndFamilyGroup_Id(UUID id, UUID groupId);
}
