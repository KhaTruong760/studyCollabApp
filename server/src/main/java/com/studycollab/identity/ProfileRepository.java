package com.studycollab.identity;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ProfileRepository extends JpaRepository<Profile, UUID> {

	/** Finds the profile for a signed-in user, using the "sub" claim from their token. */
	Optional<Profile> findByCognitoSub(String cognitoSub);

	boolean existsByHandle(String handle);

	Optional<Profile> findByHandle(String handle);

}
