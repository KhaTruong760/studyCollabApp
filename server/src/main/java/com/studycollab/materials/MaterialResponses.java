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

	/** One document in a room, with its newest file. */
	public record MaterialDetails(UUID id, String title, Instant createdAt, VersionDetails latestVersion) {

		static MaterialDetails from(Material material, DocumentVersion latestVersion) {
			VersionDetails versionDetails = new VersionDetails(
					latestVersion.getId(),
					latestVersion.getVersionNumber(),
					latestVersion.getContentType(),
					latestVersion.getSizeBytes(),
					latestVersion.getProcessingStatus(),
					latestVersion.getPageCount());
			return new MaterialDetails(material.getId(), material.getTitle(), material.getCreatedAt(), versionDetails);
		}

	}

	/** One uploaded file. pageCount is null until the worker has read the file. */
	public record VersionDetails(
			UUID id,
			int versionNumber,
			String contentType,
			long sizeBytes,
			ProcessingStatus processingStatus,
			Integer pageCount) {
	}

	/** Permission to download one file. The versionId says which version of the document it is. */
	public record DownloadLink(UUID versionId, String url, Instant expiresAt) {
	}

}
