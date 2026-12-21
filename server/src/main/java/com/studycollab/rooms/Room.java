package com.studycollab.rooms;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * A private study room. Who is in it, and with which role, is stored separately in {@link RoomMember}.
 * The table is created by V2__create_rooms_and_members.sql.
 */
@Entity
@Table(name = "study_rooms")
public class Room {

	@Id
	private UUID id;

	@Column(name = "name", nullable = false)
	private String name;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	/** Needed by JPA. Use the other constructor in application code. */
	protected Room() {
	}

	public Room(String name) {
		Instant now = Instant.now();
		this.id = UUID.randomUUID();
		this.name = name;
		this.createdAt = now;
		this.updatedAt = now;
	}

	public void rename(String newName) {
		this.name = newName;
		this.updatedAt = Instant.now();
	}

	public UUID getId() {
		return id;
	}

	public String getName() {
		return name;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

}
