package com.studycollab.materials;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface DocumentVersionRepository extends JpaRepository<DocumentVersion, UUID> {

	/** Every file this document has had, newest first. */
	List<DocumentVersion> findByMaterialIdOrderByVersionNumberDesc(UUID materialId);

	Optional<DocumentVersion> findByStorageKey(String storageKey);

}
