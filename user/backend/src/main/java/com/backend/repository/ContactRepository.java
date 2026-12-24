package com.backend.repository;

import com.backend.entity.ContactEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ContactRepository extends JpaRepository<ContactEntity, String> {

    List<ContactEntity> findAllByOrderByIdAsc();
}
