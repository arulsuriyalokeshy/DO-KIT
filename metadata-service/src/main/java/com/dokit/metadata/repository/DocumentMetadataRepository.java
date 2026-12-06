package com.dokit.metadata.repository;

import com.dokit.metadata.entity.DocumentMetadata;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DocumentMetadataRepository extends JpaRepository<DocumentMetadata, UUID> {

    Page<DocumentMetadata> findByUserIdOrderByCreatedAtDesc(String userId, Pageable pageable);

    Page<DocumentMetadata> findByUserIdAndStatusOrderByCreatedAtDesc(String userId, String status, Pageable pageable);

    Page<DocumentMetadata> findByUserIdAndFileNameContainingIgnoreCaseOrderByCreatedAtDesc(
            String userId, String fileName, Pageable pageable);

    Page<DocumentMetadata> findByUserIdAndStatusAndFileNameContainingIgnoreCaseOrderByCreatedAtDesc(
            String userId, String status, String fileName, Pageable pageable);

    List<DocumentMetadata> findByUserIdOrderByCreatedAtDesc(String userId);

    Optional<DocumentMetadata> findByIdAndUserId(UUID id, String userId);

    long countByUserId(String userId);

    long countByUserIdAndStatus(String userId, String status);

    @Query("SELECT COALESCE(SUM(d.wordCount), 0) FROM DocumentMetadata d WHERE d.userId = :userId")
    long sumWordCountByUserId(@Param("userId") String userId);
}
