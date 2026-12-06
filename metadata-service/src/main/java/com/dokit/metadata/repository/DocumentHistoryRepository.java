package com.dokit.metadata.repository;

import com.dokit.metadata.entity.DocumentHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface DocumentHistoryRepository extends JpaRepository<DocumentHistory, UUID> {

    List<DocumentHistory> findByDocumentIdOrderByCreatedAtAsc(UUID documentId);

    void deleteByDocumentId(UUID documentId);
}
