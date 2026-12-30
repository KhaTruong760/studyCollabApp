package com.studycollab.materials;

import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;

import com.studycollab.common.web.ApiException;
import com.studycollab.identity.Profile;
import com.studycollab.materials.MaterialResponses.CreatedUpload;
import com.studycollab.materials.MaterialStorage.UploadLink;
import com.studycollab.rooms.RoomAccessChecker;
import com.studycollab.rooms.RoomRole;

/**
 * Uploading files to a room.
 *
 * Rules:
 * - Editors and the owner can upload. Viewers can't.
 * - Files must be a PDF, PNG or JPEG of at most 50 MB.
 *
 * The file goes straight from the browser to S3, so large uploads don't pass through our server.
 * Asking for a link saves nothing in the database, because the upload may never happen.
 */
@Service
public class MaterialUploadService {

	public static final long MAX_FILE_SIZE_BYTES = 50L * 1024 * 1024;

	/** The same types as the document_versions_content_type_check constraint in the database. */
	private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of("application/pdf", "image/png", "image/jpeg");

	private static final Pattern SHA256_FORMAT = Pattern.compile("[0-9a-f]{64}");

	private final RoomAccessChecker roomAccessChecker;
	private final MaterialStorage materialStorage;

	public MaterialUploadService(RoomAccessChecker roomAccessChecker, MaterialStorage materialStorage) {
		this.roomAccessChecker = roomAccessChecker;
		this.materialStorage = materialStorage;
	}

	public CreatedUpload createUpload(UUID roomId, Profile me, String contentType, Long sizeBytes, String checksumSha256) {
		roomAccessChecker.requireRole(roomId, me.getId(), RoomRole.EDITOR);
		requireValidFile(contentType, sizeBytes, checksumSha256);

		UUID uploadId = UUID.randomUUID();
		String storageKey = MaterialStorage.buildStorageKey(roomId, uploadId);
		UploadLink link = materialStorage.createUploadLink(storageKey, contentType, sizeBytes, checksumSha256);

		return new CreatedUpload(uploadId, link.url(), link.headers(), link.expiresAt());
	}

	private static void requireValidFile(String contentType, Long sizeBytes, String checksumSha256) {
		if (contentType == null || !ALLOWED_CONTENT_TYPES.contains(contentType)) {
			throw ApiException.badRequest("Only PDF, PNG and JPEG files can be uploaded");
		}
		if (sizeBytes == null || sizeBytes < 1) {
			throw ApiException.badRequest("The file is empty");
		}
		if (sizeBytes > MAX_FILE_SIZE_BYTES) {
			throw ApiException.badRequest("The file is larger than 50 MB");
		}
		if (checksumSha256 == null || !SHA256_FORMAT.matcher(checksumSha256).matches()) {
			throw ApiException.badRequest("checksumSha256 must be 64 lowercase hex characters");
		}
	}

}
