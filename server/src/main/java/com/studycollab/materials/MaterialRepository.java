package com.studycollab.materials;

import java.util.List;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface MaterialRepository extends JpaRepository<Material, UUID> {

	/** The documents in a room, newest first. */
	List<Material> findByRoomIdOrderByCreatedAtDesc(UUID roomId);

}
