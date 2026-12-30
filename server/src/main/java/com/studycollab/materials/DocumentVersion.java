package com.studycollab.materials;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * One uploaded file of a {@link Material}. Replacing the file adds a new version.
 * The table is created by V4__create_materials_and_document_versions.sql.
 */
@Entity
@Table(name = "document_versions")
public class DocumentVersion {

	@Id
	private UUID id;

	@Column(name = "material_id", nullable = false, updatable = false)
	private UUID materialId;

	/** 1 for the first upload, 2 for the file that replaced it, and so on. */
	@Column(name = "version_number", nullable = false, updatable = false)
	private int versionNumber;

	/** Where the file is in the S3 bucket. */
	@Column(name = "storage_key", nullable = false, updatable = false)
	private String storageKey;

	@Column(name = "content_type", nullable = false, updatable = false)
	private String contentType;

	@Column(name = "size_bytes", nullable = false, updatable = false)
	private long sizeBytes;

	/** 64 lowercase hex characters. */
	@Column(name = "checksum_sha256", nullable = false, updatable = false)
	private String checksumSha256;

	/** The profile ID of the person who uploaded the file, or null if their profile was deleted. */
	@Column(name = "uploaded_by", updatable = false)
	private UUID uploadedBy;

	@Enumerated(EnumType.STRING)
	@Column(name = "processing_status", nullable = false)
	private ProcessingStatus processingStatus;

	/** Null until the worker has read the file. */
	@Column(name = "page_count")
	private Integer pageCount;

	/** Where the thumbnail is in the S3 bucket. Null until the worker has made it. */
	@Column(name = "thumbnail_key")
	private String thumbnailKey;

	/**
	 * Goes up by 1 for every saved annotation change.
	 *
	 * Not updatable from here on purpose. Hibernate writes every updatable column when it saves an entity,
	 * so the worker saving a page count could put back an old revision while people are drawing.
	 */
	@Column(name = "current_revision", nullable = false, updatable = false)
	private long currentRevision;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	/** Needed by JPA. Use the other constructor in application code. */
	protected DocumentVersion() {
	}

	/** A file that was just uploaded, so the worker still has to process it. */
	public DocumentVersion(
			UUID materialId,
			int versionNumber,
			String storageKey,
			String contentType,
			long sizeBytes,
			String checksumSha256,
			UUID uploadedBy) {
		this.id = UUID.randomUUID();
		this.materialId = materialId;
		this.versionNumber = versionNumber;
		this.storageKey = storageKey;
		this.contentType = contentType;
		this.sizeBytes = sizeBytes;
		this.checksumSha256 = checksumSha256;
		this.uploadedBy = uploadedBy;
		this.processingStatus = ProcessingStatus.PROCESSING;
		this.currentRevision = 0;
		this.createdAt = Instant.now();
	}

	public UUID getId() {
		return id;
	}

	public UUID getMaterialId() {
		return materialId;
	}

	public int getVersionNumber() {
		return versionNumber;
	}

	public String getStorageKey() {
		return storageKey;
	}

	public String getContentType() {
		return contentType;
	}

	public long getSizeBytes() {
		return sizeBytes;
	}

	public String getChecksumSha256() {
		return checksumSha256;
	}

	public UUID getUploadedBy() {
		return uploadedBy;
	}

	public ProcessingStatus getProcessingStatus() {
		return processingStatus;
	}

	public Integer getPageCount() {
		return pageCount;
	}

	public String getThumbnailKey() {
		return thumbnailKey;
	}

	public long getCurrentRevision() {
		return currentRevision;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

}
