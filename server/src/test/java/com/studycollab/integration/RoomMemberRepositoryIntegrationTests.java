package com.studycollab.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
import com.studycollab.rooms.Room;
import com.studycollab.rooms.RoomMember;
import com.studycollab.rooms.RoomMemberRepository;
import com.studycollab.rooms.RoomRepository;
import com.studycollab.rooms.RoomRole;

/**
 * Checks the membership rules that V2__create_rooms_and_members.sql enforces in the database itself,
 * so they hold even if a service forgets to check, or two requests race.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@ActiveProfiles("api")
class RoomMemberRepositoryIntegrationTests {

	@Autowired
	private ProfileRepository profileRepository;

	@Autowired
	private RoomRepository roomRepository;

	@Autowired
	private RoomMemberRepository roomMemberRepository;

	private Profile alice;
	private Profile bob;
	private Room room;

	@BeforeEach
	void createTwoUsersAndARoom() {
		roomMemberRepository.deleteAll();
		roomRepository.deleteAll();
		profileRepository.deleteAll();

		alice = profileRepository.save(new Profile("sub-alice", "alice", "Alice"));
		bob = profileRepository.save(new Profile("sub-bob", "bob", "Bob"));
		room = roomRepository.save(new Room("Biology Midterm"));
		roomMemberRepository.saveAndFlush(new RoomMember(room.getId(), alice.getId(), RoomRole.OWNER));
	}

	@Test
	void personCannotBeInTheSameRoomTwice() {
		RoomMember secondMembership = new RoomMember(room.getId(), alice.getId(), RoomRole.EDITOR);

		assertThatThrownBy(() -> roomMemberRepository.saveAndFlush(secondMembership))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void roomCannotHaveTwoOwners() {
		RoomMember secondOwner = new RoomMember(room.getId(), bob.getId(), RoomRole.OWNER);

		assertThatThrownBy(() -> roomMemberRepository.saveAndFlush(secondOwner))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void roomCanHaveManyEditors() {
		roomMemberRepository.saveAndFlush(new RoomMember(room.getId(), bob.getId(), RoomRole.EDITOR));

		assertThat(roomMemberRepository.findByRoomId(room.getId())).hasSize(2);
	}

	@Test
	void membershipMustPointAtARealRoom() {
		Room unsavedRoom = new Room("Never saved");
		RoomMember membership = new RoomMember(unsavedRoom.getId(), bob.getId(), RoomRole.EDITOR);

		assertThatThrownBy(() -> roomMemberRepository.saveAndFlush(membership))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void deletingARoomDeletesItsMemberships() {
		roomRepository.delete(room);
		roomRepository.flush();

		assertThat(roomMemberRepository.findByProfileId(alice.getId())).isEmpty();
	}

}
