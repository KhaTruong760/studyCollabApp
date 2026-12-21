package com.studycollab.rooms;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RoomMemberRepository extends JpaRepository<RoomMember, UUID> {

	/** The person's membership in the room, or empty if they are not a member. */
	Optional<RoomMember> findByRoomIdAndProfileId(UUID roomId, UUID profileId);

	boolean existsByRoomIdAndProfileId(UUID roomId, UUID profileId);

	/** Everyone in the room. */
	List<RoomMember> findByRoomId(UUID roomId);

	long countByRoomId(UUID roomId);

	/** Every room the person is in. */
	List<RoomMember> findByProfileId(UUID profileId);

}
