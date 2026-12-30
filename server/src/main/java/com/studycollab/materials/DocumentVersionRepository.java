package com.studycollab.materials;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface DocumentVersionRepository extends JpaRepository<DocumentVersion, UUID> {

	/** Every file this document has had, newest first. */
	List<DocumentVersion> findByMaterialIdOrderByVersionNumberDesc(UUID materialId);

	/** The newest file of one document. */
	Optional<DocumentVersion> findFirstByMaterialIdOrderByVersionNumberDesc(UUID materialId);

	/** Every file of several documents, in one query. Oldest version first. */
	List<DocumentVersion> findByMaterialIdInOrderByVersionNumberAsc(Collection<UUID> materialIds);

	Optional<DocumentVersion> findByStorageKey(String storageKey);

}
