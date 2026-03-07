package com.dividend1s.document.repository;

import com.dividend1s.document.entity.ParsedRegistry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ParsedRegistryRepository extends JpaRepository<ParsedRegistry, UUID> {
    Optional<ParsedRegistry> findByDocumentId(UUID documentId);
}
