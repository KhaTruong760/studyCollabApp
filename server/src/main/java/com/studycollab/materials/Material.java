package com.studycollab.materials;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * A document in a room, as shown in the documents list. The uploaded files are {@link DocumentVersion}s.
 * The table is created by V4__create_materials_and_document_versions.sql.
 */
@Entity
@Table(name = "materials")
public class Material {

	@Id
	private UUID id;

	@Column(name = "room_id", nullable = false, updatable = false)
	private UUID roomId;

	@Column(name = "title", nullable = false)
	private String title;

	/** The profile ID of the person who added the document, or null if their profile was deleted. */
	@Column(name = "uploaded_by", updatable = false)
	private UUID uploadedBy;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	/** Needed by JPA. Use the other constructor in application code. */
	protected Material() {
	}

	public Material(UUID roomId, String title, UUID uploadedBy) {
		Instant now = Instant.now();
		this.id = UUID.randomUUID();
		this.roomId = roomId;
		this.title = title;
		this.uploadedBy = uploadedBy;
		this.createdAt = now;
		this.updatedAt = now;
	}

	public UUID getId() {
		return id;
	}

	public UUID getRoomId() {
		return roomId;
	}

	public String getTitle() {
		return title;
	}

	public UUID getUploadedBy() {
		return uploadedBy;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

}
