package com.studycollab.rooms;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.studycollab.identity.CurrentProfileLookup;
import com.studycollab.identity.Profile;
import com.studycollab.rooms.RoomResponses.MemberDetails;
import com.studycollab.rooms.RoomResponses.RoomDetails;
import com.studycollab.rooms.RoomResponses.RoomSummary;

/**
 * REST endpoints for rooms and their members. The permission rules are in {@link RoomService}.
 *
 * Members are identified by their profile ID (the "userId" in responses).
 */
@RestController
// Written out in full because our Profile entity has the same name as Spring's @Profile annotation.
@org.springframework.context.annotation.Profile("api")
public class RoomController {

	private final RoomService roomService;
	private final CurrentProfileLookup currentProfileLookup;

	public RoomController(RoomService roomService, CurrentProfileLookup currentProfileLookup) {
		this.roomService = roomService;
		this.currentProfileLookup = currentProfileLookup;
	}

	@PostMapping("/api/rooms")
	public ResponseEntity<RoomDetails> createRoom(
			@AuthenticationPrincipal Jwt accessToken,
			@RequestBody RoomNameRequest request) {
		Profile me = currentProfileLookup.requireProfile(accessToken);
		RoomDetails room = roomService.createRoom(me, request.name());
		return ResponseEntity.status(HttpStatus.CREATED).body(room);
	}

	@GetMapping("/api/rooms")
	public List<RoomSummary> listMyRooms(@AuthenticationPrincipal Jwt accessToken) {
		Profile me = currentProfileLookup.requireProfile(accessToken);
		return roomService.listMyRooms(me);
	}

	@GetMapping("/api/rooms/{roomId}")
	public RoomDetails getRoom(
			@AuthenticationPrincipal Jwt accessToken,
			@PathVariable UUID roomId) {
		Profile me = currentProfileLookup.requireProfile(accessToken);
		return roomService.getRoom(roomId, me.getId());
	}

	@PatchMapping("/api/rooms/{roomId}")
	public RoomDetails renameRoom(
			@AuthenticationPrincipal Jwt accessToken,
			@PathVariable UUID roomId,
			@RequestBody RoomNameRequest request) {
		Profile me = currentProfileLookup.requireProfile(accessToken);
		return roomService.renameRoom(roomId, me, request.name());
	}

	@PostMapping("/api/rooms/{roomId}/members")
	public ResponseEntity<MemberDetails> addMember(
			@AuthenticationPrincipal Jwt accessToken,
			@PathVariable UUID roomId,
			@RequestBody AddMemberRequest request) {
		Profile me = currentProfileLookup.requireProfile(accessToken);
		MemberDetails member = roomService.addMember(roomId, me, request.handle(), request.role());
		return ResponseEntity.status(HttpStatus.CREATED).body(member);
	}

	@PutMapping("/api/rooms/{roomId}/members/{userId}/role")
	public MemberDetails changeMemberRole(
			@AuthenticationPrincipal Jwt accessToken,
			@PathVariable UUID roomId,
			@PathVariable UUID userId,
			@RequestBody ChangeRoleRequest request) {
		Profile me = currentProfileLookup.requireProfile(accessToken);
		return roomService.changeMemberRole(roomId, me, userId, request.role());
	}

	/** Removes a member. Members use this with their own userId to leave the room. */
	@DeleteMapping("/api/rooms/{roomId}/members/{userId}")
	public ResponseEntity<Void> removeMember(
			@AuthenticationPrincipal Jwt accessToken,
			@PathVariable UUID roomId,
			@PathVariable UUID userId) {
		Profile me = currentProfileLookup.requireProfile(accessToken);
		roomService.removeMember(roomId, me, userId);
		return ResponseEntity.noContent().build();
	}

	/** Used to create and to rename a room. */
	public record RoomNameRequest(String name) {
	}

	public record AddMemberRequest(String handle, RoomRole role) {
	}

	public record ChangeRoleRequest(RoomRole role) {
	}

}
