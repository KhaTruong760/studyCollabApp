package com.studycollab.materials;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.studycollab.identity.CurrentProfileLookup;
import com.studycollab.identity.Profile;
import com.studycollab.materials.MaterialResponses.CreatedUpload;
import com.studycollab.materials.MaterialResponses.DownloadLink;
import com.studycollab.materials.MaterialResponses.MaterialDetails;

/**
 * REST endpoints for the documents in a room. The rules are in {@link MaterialService} for reading
 * and {@link MaterialUploadService} for uploading.
 */
@RestController
// Written out in full because our Profile entity has the same name as Spring's @Profile annotation.
@org.springframework.context.annotation.Profile("api")
public class MaterialController {

	private final MaterialService materialService;
	private final MaterialUploadService materialUploadService;
	private final CurrentProfileLookup currentProfileLookup;

	public MaterialController(
			MaterialService materialService,
			MaterialUploadService materialUploadService,
			CurrentProfileLookup currentProfileLookup) {
		this.materialService = materialService;
		this.materialUploadService = materialUploadService;
		this.currentProfileLookup = currentProfileLookup;
	}

	@GetMapping("/api/rooms/{roomId}/materials")
	public List<MaterialDetails> listMaterials(
			@AuthenticationPrincipal Jwt accessToken,
			@PathVariable UUID roomId) {
		Profile me = currentProfileLookup.requireProfile(accessToken);
		return materialService.listMaterials(roomId, me);
	}

	/** A link to the newest version of the document's file. The web app opens it with pdf.js. */
	@GetMapping("/api/rooms/{roomId}/materials/{materialId}/download-link")
	public DownloadLink createDownloadLink(
			@AuthenticationPrincipal Jwt accessToken,
			@PathVariable UUID roomId,
			@PathVariable UUID materialId) {
		Profile me = currentProfileLookup.requireProfile(accessToken);
		return materialService.createDownloadLink(roomId, materialId, me);
	}

	/** The first step of an upload: get a link to send the file to. */
	@PostMapping("/api/rooms/{roomId}/uploads")
	public ResponseEntity<CreatedUpload> createUpload(
			@AuthenticationPrincipal Jwt accessToken,
			@PathVariable UUID roomId,
			@RequestBody CreateUploadRequest request) {
		Profile me = currentProfileLookup.requireProfile(accessToken);
		CreatedUpload upload = materialUploadService.createUpload(
				roomId, me, request.contentType(), request.sizeBytes(), request.checksumSha256());
		return ResponseEntity.status(HttpStatus.CREATED).body(upload);
	}

	/** The last step of an upload: add the uploaded file to the room as a document. Safe to repeat. */
	@PostMapping("/api/rooms/{roomId}/uploads/{uploadId}/finalize")
	public MaterialDetails finalizeUpload(
			@AuthenticationPrincipal Jwt accessToken,
			@PathVariable UUID roomId,
			@PathVariable UUID uploadId,
			@RequestBody FinalizeUploadRequest request) {
		Profile me = currentProfileLookup.requireProfile(accessToken);
		return materialUploadService.finalizeUpload(roomId, uploadId, me, request.title());
	}

	/** Describes the file the browser is about to upload. */
	public record CreateUploadRequest(String contentType, Long sizeBytes, String checksumSha256) {
	}

	/** The title shown in the documents list. */
	public record FinalizeUploadRequest(String title) {
	}

}
