package com.studycollab.materials;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MaterialRepository extends JpaRepository<Material, UUID> {

	/** The documents in a room, newest first. */
	List<Material> findByRoomIdOrderByCreatedAtDesc(UUID roomId);

	/** Finds a document only if it is in this room, so a member of one room can't open another room's documents. */
	Optional<Material> findByIdAndRoomId(UUID id, UUID roomId);

}
