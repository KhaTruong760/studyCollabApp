package com.studycollab.rooms;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * An invite link to a room. It works for any number of people until it expires.
 * The table is created by V3__create_room_invites.sql.
 */
@Entity
@Table(name = "room_invites")
public class RoomInvite {

	/** How long a link works after it is created. */
	public static final Duration LIFETIME = Duration.ofDays(7);

	@Id
	private UUID id;

	@Column(name = "room_id", nullable = false, updatable = false)
	private UUID roomId;

	/** The profile ID of the person who created the link. */
	@Column(name = "invited_by", nullable = false, updatable = false)
	private UUID invitedBy;

	/** See {@link InviteTokens} for why we store a hash. */
	@Column(name = "token_hash", nullable = false, updatable = false)
	private String tokenHash;

	@Enumerated(EnumType.STRING)
	@Column(name = "role", nullable = false, updatable = false)
	private RoomRole role;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "expires_at", nullable = false, updatable = false)
	private Instant expiresAt;

	/** Needed by JPA. Use the other constructor in application code. */
	protected RoomInvite() {
	}

	/** createdAt is a parameter so tests can create an invite that has already expired. */
	public RoomInvite(UUID roomId, UUID invitedBy, String tokenHash, RoomRole role, Instant createdAt) {
		this.id = UUID.randomUUID();
		this.roomId = roomId;
		this.invitedBy = invitedBy;
		this.tokenHash = tokenHash;
		this.role = role;
		this.createdAt = createdAt;
		this.expiresAt = createdAt.plus(LIFETIME);
	}

	public boolean isExpired() {
		Instant now = Instant.now();
		return !now.isBefore(expiresAt);
	}

	public UUID getId() {
		return id;
	}

	public UUID getRoomId() {
		return roomId;
	}

	public UUID getInvitedBy() {
		return invitedBy;
	}

	public String getTokenHash() {
		return tokenHash;
	}

	public RoomRole getRole() {
		return role;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getExpiresAt() {
		return expiresAt;
	}

}
