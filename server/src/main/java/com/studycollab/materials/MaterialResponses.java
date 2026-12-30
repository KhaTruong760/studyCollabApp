package com.studycollab.materials;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * The JSON shapes the document endpoints return. Grouped in one file because they are small and used together.
 */
public final class MaterialResponses {

	private MaterialResponses() {
	}

	/**
	 * Permission to upload one file. The web app sends the file with a PUT request to uploadUrl,
	 * including every header in uploadHeaders. The uploadId says which upload it was afterwards.
	 */
	public record CreatedUpload(UUID uploadId, String uploadUrl, Map<String, String> uploadHeaders, Instant expiresAt) {
	}

}
