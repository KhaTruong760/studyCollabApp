package com.studycollab.materials;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.studycollab.common.web.ApiException;
import com.studycollab.identity.Profile;
import com.studycollab.materials.MaterialResponses.CreatedUpload;
import com.studycollab.materials.MaterialResponses.MaterialDetails;
import com.studycollab.materials.MaterialResponses.VersionDetails;
import com.studycollab.materials.MaterialStorage.StoredFile;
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
 * An upload has three steps, so large files don't pass through our server:
 * 1. createUpload gives the browser a link. Nothing is saved yet, because the upload may never happen.
 * 2. The browser sends the file straight to S3.
 * 3. finalizeUpload checks that the file arrived, and adds the document to the room.
 */
@Service
public class MaterialUploadService {

	public static final long MAX_FILE_SIZE_BYTES = 50L * 1024 * 1024;

	/** Must match materials_title_length in V4__create_materials_and_document_versions.sql. */
	static final int MAX_TITLE_LENGTH = 200;

	/** The same types as the document_versions_content_type_check constraint in the database. */
	private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of("application/pdf", "image/png", "image/jpeg");

	private static final Pattern SHA256_FORMAT = Pattern.compile("[0-9a-f]{64}");

	private final RoomAccessChecker roomAccessChecker;
	private final MaterialStorage materialStorage;
	private final MaterialRepository materialRepository;
	private final DocumentVersionRepository documentVersionRepository;

	public MaterialUploadService(
			RoomAccessChecker roomAccessChecker,
			MaterialStorage materialStorage,
			MaterialRepository materialRepository,
			DocumentVersionRepository documentVersionRepository) {
		this.roomAccessChecker = roomAccessChecker;
		this.materialStorage = materialStorage;
		this.materialRepository = materialRepository;
		this.documentVersionRepository = documentVersionRepository;
	}

	public CreatedUpload createUpload(UUID roomId, Profile me, String contentType, Long sizeBytes, String checksumSha256) {
		roomAccessChecker.requireRole(roomId, me.getId(), RoomRole.EDITOR);
		requireValidFile(contentType, sizeBytes, checksumSha256);

		UUID uploadId = UUID.randomUUID();
		String storageKey = MaterialStorage.buildStorageKey(roomId, uploadId);
		UploadLink link = materialStorage.createUploadLink(storageKey, contentType, sizeBytes, checksumSha256);

		return new CreatedUpload(uploadId, link.url(), link.headers(), link.expiresAt());
	}

	/**
	 * Adds an uploaded file to the room as a new document.
	 *
	 * Finalizing the same upload again returns the document it already made, so the web app can
	 * safely retry when it doesn't get an answer.
	 */
	@Transactional
	public MaterialDetails finalizeUpload(UUID roomId, UUID uploadId, Profile me, String requestedTitle) {
		roomAccessChecker.requireRole(roomId, me.getId(), RoomRole.EDITOR);

		String storageKey = MaterialStorage.buildStorageKey(roomId, uploadId);
		Optional<DocumentVersion> existingVersion = documentVersionRepository.findByStorageKey(storageKey);
		if (existingVersion.isPresent()) {
			DocumentVersion version = existingVersion.get();
			Material material = materialRepository.findById(version.getMaterialId()).orElseThrow();
			return buildMaterialDetails(material, version);
		}

		String title = cleanTitle(requestedTitle);

		Optional<StoredFile> foundFile = materialStorage.findFile(storageKey);
		if (foundFile.isEmpty()) {
			throw ApiException.conflict("The file has not been uploaded yet");
		}
		// The link already limits what can be uploaded. We check again using what S3 really received,
		// so nothing in the database depends on what the browser told us.
		StoredFile file = foundFile.get();
		requireValidFile(file.contentType(), file.sizeBytes(), file.checksumSha256());

		Material material = new Material(roomId, title, me.getId());
		materialRepository.save(material);

		int firstVersionNumber = 1;
		DocumentVersion version = new DocumentVersion(
				material.getId(),
				firstVersionNumber,
				storageKey,
				file.contentType(),
				file.sizeBytes(),
				file.checksumSha256(),
				me.getId());
		documentVersionRepository.save(version);

		return buildMaterialDetails(material, version);
	}

	private static MaterialDetails buildMaterialDetails(Material material, DocumentVersion version) {
		VersionDetails versionDetails = new VersionDetails(
				version.getId(),
				version.getVersionNumber(),
				version.getContentType(),
				version.getSizeBytes(),
				version.getProcessingStatus(),
				version.getPageCount());
		return new MaterialDetails(material.getId(), material.getTitle(), material.getCreatedAt(), versionDetails);
	}

	private static String cleanTitle(String requestedTitle) {
		if (requestedTitle == null || requestedTitle.isBlank()) {
			throw ApiException.badRequest("Enter a title for the document");
		}
		String title = requestedTitle.strip();
		if (title.length() > MAX_TITLE_LENGTH) {
			throw ApiException.badRequest("The title can be at most " + MAX_TITLE_LENGTH + " characters");
		}
		return title;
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
