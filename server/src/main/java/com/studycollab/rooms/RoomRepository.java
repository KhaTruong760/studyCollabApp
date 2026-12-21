package com.studycollab.rooms;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import jakarta.persistence.LockModeType;

public interface RoomRepository extends JpaRepository<Room, UUID> {

	/**
	 * Loads the room and locks its row until the transaction ends (SELECT ... FOR UPDATE).
	 * A second transaction that asks for the same lock waits until the first one finishes.
	 * Used when adding members, so two requests can't both see 9 members and both add one.
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<Room> findWithLockById(UUID id);

}
