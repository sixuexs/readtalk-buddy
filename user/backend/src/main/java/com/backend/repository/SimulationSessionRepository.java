package com.backend.repository;

import com.backend.entity.SimulationSessionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SimulationSessionRepository extends JpaRepository<SimulationSessionEntity, String> {

    List<SimulationSessionEntity> findAllByOrderByLastActivityDesc();

    List<SimulationSessionEntity> findByScoreIsNotNullOrderByScoredAtAsc();
}
