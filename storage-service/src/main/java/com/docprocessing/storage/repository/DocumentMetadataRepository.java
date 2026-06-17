package com.docprocessing.storage.repository;

import com.docprocessing.storage.entity.DocumentMetadata;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DocumentMetadataRepository extends JpaRepository<DocumentMetadata, UUID> {

    Optional<DocumentMetadata> findByFileId(String fileId);

    boolean existsByKafkaEventId(String kafkaEventId);

    List<DocumentMetadata> findByFolderIdOrderByCreatedAtAsc(String folderId);

    @Query("SELECT COUNT(d) FROM DocumentMetadata d WHERE d.folderId = :folderId")
    long countByFolderId(String folderId);
}
