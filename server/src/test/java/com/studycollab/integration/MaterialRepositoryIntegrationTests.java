package com.studycollab.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import com.studycollab.TestcontainersConfiguration;
import com.studycollab.identity.Profile;
import com.studycollab.identity.ProfileRepository;
import com.studycollab.materials.DocumentVersion;
import com.studycollab.materials.DocumentVersionRepository;
import com.studycollab.materials.Material;
import com.studycollab.materials.MaterialRepository;
import com.studycollab.materials.ProcessingStatus;
import com.studycollab.rooms.Room;
import com.studycollab.rooms.RoomRepository;

/**
 * Checks the document rules that V4__create_materials_and_document_versions.sql enforces in the database itself,
 * so they hold even if a service forgets to check, or two requests race.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@ActiveProfiles("api")
class MaterialRepositoryIntegrationTests {

	private static final String CHECKSUM = "ab".repeat(32);

	@Autowired
	private ProfileRepository profileRepository;

	@Autowired
	private RoomRepository roomRepository;

	@Autowired
	private MaterialRepository materialRepository;

	@Autowired
	private DocumentVersionRepository documentVersionRepository;

	private Profile alice;
	private Room room;
	private Material material;

	@BeforeEach
	void createARoomWithADocument() {
		roomRepository.deleteAll();
		profileRepository.deleteAll();

		alice = profileRepository.save(new Profile("sub-alice", "alice", "Alice"));
		room = roomRepository.save(new Room("Biology Midterm"));
		material = materialRepository.saveAndFlush(new Material(room.getId(), "Chapter 1", alice.getId()));
	}

	@Test
	void newVersionStartsUnprocessedAndWithoutAnnotations() {
		documentVersionRepository.saveAndFlush(createVersion(1, "first-file"));

		List<DocumentVersion> versions = documentVersionRepository.findByMaterialIdOrderByVersionNumberDesc(material.getId());
		assertThat(versions).hasSize(1);
		assertThat(versions.get(0).getProcessingStatus()).isEqualTo(ProcessingStatus.PROCESSING);
		assertThat(versions.get(0).getCurrentRevision()).isZero();
		assertThat(versions.get(0).getPageCount()).isNull();
	}

	@Test
	void versionNumberCannotBeUsedTwice() {
		documentVersionRepository.saveAndFlush(createVersion(1, "first-file"));

		assertThatThrownBy(() -> documentVersionRepository.saveAndFlush(createVersion(1, "second-file")))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void uploadedFileCannotBeAddedTwice() {
		documentVersionRepository.saveAndFlush(createVersion(1, "same-file"));

		assertThatThrownBy(() -> documentVersionRepository.saveAndFlush(createVersion(2, "same-file")))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void deletingARoomDeletesItsDocuments() {
		documentVersionRepository.saveAndFlush(createVersion(1, "first-file"));

		roomRepository.delete(room);
		roomRepository.flush();

		assertThat(materialRepository.findByRoomIdOrderByCreatedAtDesc(room.getId())).isEmpty();
		assertThat(documentVersionRepository.findByMaterialIdOrderByVersionNumberDesc(material.getId())).isEmpty();
	}

	@Test
	void deletingTheUploadersProfileKeepsTheDocument() {
		documentVersionRepository.saveAndFlush(createVersion(1, "first-file"));

		profileRepository.delete(alice);
		profileRepository.flush();

		List<Material> materials = materialRepository.findByRoomIdOrderByCreatedAtDesc(room.getId());
		assertThat(materials).hasSize(1);
		assertThat(materials.get(0).getUploadedBy()).isNull();
	}

	private DocumentVersion createVersion(int versionNumber, String storageKey) {
		return new DocumentVersion(
				material.getId(), versionNumber, storageKey, "application/pdf", 1000, CHECKSUM, alice.getId());
	}

}
