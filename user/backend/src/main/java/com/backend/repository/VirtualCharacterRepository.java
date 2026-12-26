package com.backend.repository;

import com.backend.entity.VirtualCharacterEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface VirtualCharacterRepository extends JpaRepository<VirtualCharacterEntity, String> {

    List<VirtualCharacterEntity> findAllByOrderByIdAsc();
}
