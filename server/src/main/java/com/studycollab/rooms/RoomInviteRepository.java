package com.studycollab.rooms;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

public interface RoomInviteRepository extends JpaRepository<RoomInvite, UUID> {

	Optional<RoomInvite> findByTokenHash(String tokenHash);

	/**
	 * Loads the invite and locks its row until the transaction ends (SELECT ... FOR UPDATE).
	 * Used when joining, so the invite can't be deleted halfway through. It also makes two clicks
	 * on "Join" run one after the other, so the second one sees that the person is already a member.
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	Optional<RoomInvite> findWithLockByTokenHash(String tokenHash);

	/** Makes every link to the room stop working. */
	@Modifying
	@Query("DELETE FROM RoomInvite invite WHERE invite.roomId = :roomId")
	void deleteAllForRoom(@Param("roomId") UUID roomId);

}
