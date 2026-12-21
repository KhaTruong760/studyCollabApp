package com.studycollab.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Optional;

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

/**
 * Checks the profiles table created by V1__create_profiles.sql against a real Postgres.
 *
 * The rules tested here (unique handle, handle format, one profile per Cognito user)
 * are enforced by the database, so they hold even if application code forgets to check.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@ActiveProfiles("api")
class ProfileRepositoryIntegrationTests {

	@Autowired
	private ProfileRepository profileRepository;

	@BeforeEach
	void deleteAllProfiles() {
		profileRepository.deleteAll();
	}

	@Test
	void savedProfileCanBeFoundByCognitoSub() {
		profileRepository.saveAndFlush(new Profile("cognito-sub-alice", "alice", "Alice Nguyen"));

		Optional<Profile> foundProfile = profileRepository.findByCognitoSub("cognito-sub-alice");

		assertThat(foundProfile).isPresent();
		assertThat(foundProfile.get().getHandle()).isEqualTo("alice");
		assertThat(foundProfile.get().getDisplayName()).isEqualTo("Alice Nguyen");
		assertThat(profileRepository.existsByHandle("alice")).isTrue();
		assertThat(profileRepository.existsByHandle("bob")).isFalse();
	}

	@Test
	void twoProfilesCannotShareAHandle() {
		profileRepository.saveAndFlush(new Profile("cognito-sub-alice", "alice", "Alice"));

		Profile secondAlice = new Profile("cognito-sub-other", "alice", "Another Alice");

		assertThatThrownBy(() -> profileRepository.saveAndFlush(secondAlice))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void oneCognitoUserCannotHaveTwoProfiles() {
		profileRepository.saveAndFlush(new Profile("cognito-sub-alice", "alice", "Alice"));

		Profile secondProfileForAlice = new Profile("cognito-sub-alice", "alice_2", "Alice again");

		assertThatThrownBy(() -> profileRepository.saveAndFlush(secondProfileForAlice))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void handleWithUppercaseLettersIsRejected() {
		Profile profile = new Profile("cognito-sub-alice", "Alice", "Alice");

		assertThatThrownBy(() -> profileRepository.saveAndFlush(profile))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void handleThatIsTooShortIsRejected() {
		Profile profile = new Profile("cognito-sub-alice", "al", "Alice");

		assertThatThrownBy(() -> profileRepository.saveAndFlush(profile))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void blankDisplayNameIsRejected() {
		Profile profile = new Profile("cognito-sub-alice", "alice", "   ");

		assertThatThrownBy(() -> profileRepository.saveAndFlush(profile))
				.isInstanceOf(DataIntegrityViolationException.class);
	}

}
