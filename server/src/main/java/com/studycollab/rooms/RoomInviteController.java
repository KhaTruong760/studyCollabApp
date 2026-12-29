package com.studycollab.rooms;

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
import com.studycollab.rooms.RoomResponses.CreatedInvite;
import com.studycollab.rooms.RoomResponses.InvitePreview;
import com.studycollab.rooms.RoomResponses.RoomDetails;

/**
 * REST endpoints for invite links. The rules are in {@link RoomInviteService}.
 *
 * All of them need a signed-in user. The invite page sends signed-out visitors to sign in first.
 */
@RestController
// Written out in full because our Profile entity has the same name as Spring's @Profile annotation.
@org.springframework.context.annotation.Profile("api")
public class RoomInviteController {

	private final RoomInviteService roomInviteService;
	private final CurrentProfileLookup currentProfileLookup;

	public RoomInviteController(RoomInviteService roomInviteService, CurrentProfileLookup currentProfileLookup) {
		this.roomInviteService = roomInviteService;
		this.currentProfileLookup = currentProfileLookup;
	}

	/** The web app builds the link from the returned token: /invite/{token}. */
	@PostMapping("/api/rooms/{roomId}/invites")
	public ResponseEntity<CreatedInvite> createInvite(
			@AuthenticationPrincipal Jwt accessToken,
			@PathVariable UUID roomId,
			@RequestBody CreateInviteRequest request) {
		Profile me = currentProfileLookup.requireProfile(accessToken);
		CreatedInvite invite = roomInviteService.createInvite(roomId, me, request.role());
		return ResponseEntity.status(HttpStatus.CREATED).body(invite);
	}

	@GetMapping("/api/invites/{token}")
	public InvitePreview previewInvite(@PathVariable String token) {
		return roomInviteService.previewInvite(token);
	}

	@PostMapping("/api/invites/{token}/accept")
	public RoomDetails acceptInvite(
			@AuthenticationPrincipal Jwt accessToken,
			@PathVariable String token) {
		Profile me = currentProfileLookup.requireProfile(accessToken);
		return roomInviteService.acceptInvite(token, me);
	}

	public record CreateInviteRequest(RoomRole role) {
	}

}
