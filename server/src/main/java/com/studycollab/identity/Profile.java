package com.studycollab.identity;

import java.time.Instant;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * The app's record of a person: their handle and display name.
 *
 * Cognito handles the login itself. A profile is linked to the Cognito user through cognitoSub,
 * the "sub" claim in their token. The table is created by V1__create_profiles.sql.
 */
@Entity
@Table(name = "profiles")
public class Profile {

	@Id
	private UUID id;

	@Column(name = "cognito_sub", nullable = false, unique = true, updatable = false)
	private String cognitoSub;

	@Column(name = "handle", nullable = false, unique = true)
	private String handle;

	@Column(name = "display_name", nullable = false)
	private String displayName;

	@Column(name = "created_at", nullable = false, updatable = false)
	private Instant createdAt;

	@Column(name = "updated_at", nullable = false)
	private Instant updatedAt;

	/** Needed by JPA. Use the other constructor in application code. */
	protected Profile() {
	}

	public Profile(String cognitoSub, String handle, String displayName) {
		Instant now = Instant.now();
		this.id = UUID.randomUUID();
		this.cognitoSub = cognitoSub;
		this.handle = handle;
		this.displayName = displayName;
		this.createdAt = now;
		this.updatedAt = now;
	}

	public UUID getId() {
		return id;
	}

	public String getCognitoSub() {
		return cognitoSub;
	}

	public String getHandle() {
		return handle;
	}

	public String getDisplayName() {
		return displayName;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public Instant getUpdatedAt() {
		return updatedAt;
	}

}
