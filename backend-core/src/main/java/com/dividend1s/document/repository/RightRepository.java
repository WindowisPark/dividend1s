package com.dividend1s.document.repository;

import com.dividend1s.document.entity.Right;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface RightRepository extends JpaRepository<Right, UUID> {
    List<Right> findByParsedRegistryId(UUID parsedRegistryId);
    List<Right> findByParsedRegistryIdAndIsCancelledFalse(UUID parsedRegistryId);
}
