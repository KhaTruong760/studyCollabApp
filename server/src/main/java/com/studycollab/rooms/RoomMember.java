package com.studycollab.rooms;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * One person's membership in one room, with their role.
 *
 * The room and the profile are stored as plain IDs rather than JPA relationships,
 * so loading a membership never loads other rows behind your back.
 */
@Entity
@Table(name = "room_members")
public class RoomMember {

	@Id
	private UUID id;

	@Column(name = "room_id", nullable = false, updatable = false)
	private UUID roomId;

	@Column(name = "profile_id", nullable = false, updatable = false)
	private UUID profileId;

	@Enumerated(EnumType.STRING)
	@Column(name = "role", nullable = false)
	private RoomRole role;

	@Column(name = "joined_at", nullable = false, updatable = false)
	private Instant joinedAt;

	/** Needed by JPA. Use the other constructor in application code. */
	protected RoomMember() {
	}

	public RoomMember(UUID roomId, UUID profileId, RoomRole role) {
		this.id = UUID.randomUUID();
		this.roomId = roomId;
		this.profileId = profileId;
		this.role = role;
		this.joinedAt = Instant.now();
	}

	public void changeRole(RoomRole newRole) {
		this.role = newRole;
	}

	public UUID getId() {
		return id;
	}

	public UUID getRoomId() {
		return roomId;
	}

	public UUID getProfileId() {
		return profileId;
	}

	public RoomRole getRole() {
		return role;
	}

	public Instant getJoinedAt() {
		return joinedAt;
	}

}
