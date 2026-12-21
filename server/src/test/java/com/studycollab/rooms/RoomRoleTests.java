package com.studycollab.rooms;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RoomRoleTests {

	@Test
	void everyRoleIsAtLeastItself() {
		assertThat(RoomRole.VIEWER.isAtLeast(RoomRole.VIEWER)).isTrue();
		assertThat(RoomRole.EDITOR.isAtLeast(RoomRole.EDITOR)).isTrue();
		assertThat(RoomRole.OWNER.isAtLeast(RoomRole.OWNER)).isTrue();
	}

	@Test
	void higherRolesIncludeLowerOnes() {
		assertThat(RoomRole.OWNER.isAtLeast(RoomRole.EDITOR)).isTrue();
		assertThat(RoomRole.OWNER.isAtLeast(RoomRole.VIEWER)).isTrue();
		assertThat(RoomRole.EDITOR.isAtLeast(RoomRole.VIEWER)).isTrue();
	}

	@Test
	void lowerRolesDoNotIncludeHigherOnes() {
		assertThat(RoomRole.VIEWER.isAtLeast(RoomRole.EDITOR)).isFalse();
		assertThat(RoomRole.EDITOR.isAtLeast(RoomRole.OWNER)).isFalse();
	}

}
