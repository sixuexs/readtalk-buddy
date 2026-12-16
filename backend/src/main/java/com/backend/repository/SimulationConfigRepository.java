package com.backend.repository;

import com.backend.document.SimulationConfigDocument;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface SimulationConfigRepository extends MongoRepository<SimulationConfigDocument, String> {
}
