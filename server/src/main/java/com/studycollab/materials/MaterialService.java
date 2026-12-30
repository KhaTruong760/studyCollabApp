package com.studycollab.materials;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.studycollab.common.web.ApiException;
import com.studycollab.identity.Profile;
import com.studycollab.materials.MaterialResponses.DownloadLink;
import com.studycollab.materials.MaterialResponses.MaterialDetails;
import com.studycollab.materials.MaterialStorage.SignedDownload;
import com.studycollab.rooms.RoomAccessChecker;
import com.studycollab.rooms.RoomRole;

/**
 * Reading the documents in a room. Every member can do this, including viewers.
 * Adding documents is in {@link MaterialUploadService}.
 */
@Service
public class MaterialService {

	private final RoomAccessChecker roomAccessChecker;
	private final MaterialStorage materialStorage;
	private final MaterialRepository materialRepository;
	private final DocumentVersionRepository documentVersionRepository;

	public MaterialService(
			RoomAccessChecker roomAccessChecker,
			MaterialStorage materialStorage,
			MaterialRepository materialRepository,
			DocumentVersionRepository documentVersionRepository) {
		this.roomAccessChecker = roomAccessChecker;
		this.materialStorage = materialStorage;
		this.materialRepository = materialRepository;
		this.documentVersionRepository = documentVersionRepository;
	}

	/** Every document in the room, newest first. */
	@Transactional(readOnly = true)
	public List<MaterialDetails> listMaterials(UUID roomId, Profile me) {
		roomAccessChecker.requireRole(roomId, me.getId(), RoomRole.VIEWER);

		List<Material> materials = materialRepository.findByRoomIdOrderByCreatedAtDesc(roomId);
		Map<UUID, DocumentVersion> latestVersions = findLatestVersions(materials);

		List<MaterialDetails> details = new ArrayList<>();
		for (Material material : materials) {
			DocumentVersion latestVersion = latestVersions.get(material.getId());
			details.add(MaterialDetails.from(material, latestVersion));
		}
		return details;
	}

	/** A link to the newest version of a document's file. */
	@Transactional(readOnly = true)
	public DownloadLink createDownloadLink(UUID roomId, UUID materialId, Profile me) {
		roomAccessChecker.requireRole(roomId, me.getId(), RoomRole.VIEWER);

		Material material = materialRepository.findByIdAndRoomId(materialId, roomId)
				.orElseThrow(() -> ApiException.notFound("Document not found"));
		// A document is always saved together with its first version, so there is at least one.
		DocumentVersion latestVersion = documentVersionRepository
				.findFirstByMaterialIdOrderByVersionNumberDesc(material.getId())
				.orElseThrow();

		SignedDownload download = materialStorage.createDownloadLink(latestVersion.getStorageKey());
		return new DownloadLink(latestVersion.getId(), download.url(), download.expiresAt());
	}

	/** The newest version of each document, by document ID. Uses one query, however many documents there are. */
	private Map<UUID, DocumentVersion> findLatestVersions(List<Material> materials) {
		List<UUID> materialIds = new ArrayList<>();
		for (Material material : materials) {
			materialIds.add(material.getId());
		}

		List<DocumentVersion> versions = documentVersionRepository.findByMaterialIdInOrderByVersionNumberAsc(materialIds);
		Map<UUID, DocumentVersion> latestVersions = new HashMap<>();
		for (DocumentVersion version : versions) {
			// Older versions come first, so a newer one replaces them here.
			latestVersions.put(version.getMaterialId(), version);
		}
		return latestVersions;
	}

}
