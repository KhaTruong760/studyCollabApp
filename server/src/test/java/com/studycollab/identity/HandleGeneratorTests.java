package com.studycollab.identity;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class HandleGeneratorTests {

	private final HandleGenerator handleGenerator = new HandleGenerator();

	@Test
	void lowercasesAndJoinsWordsWithUnderscores() {
		assertThat(handleGenerator.baseHandleFrom("Alice Nguyen")).isEqualTo("alice_nguyen");
	}

	@Test
	void removesVietnameseAccents() {
		assertThat(handleGenerator.baseHandleFrom("Lan Nguyễn")).isEqualTo("lan_nguyen");
		assertThat(handleGenerator.baseHandleFrom("Đỗ Minh Đức")).isEqualTo("do_minh_duc");
	}

	@Test
	void removesPunctuationAndExtraSpaces() {
		assertThat(handleGenerator.baseHandleFrom("  --Bob   O'Brien!! ")).isEqualTo("bob_o_brien");
	}

	@Test
	void keepsDigits() {
		assertThat(handleGenerator.baseHandleFrom("Group 7 Study")).isEqualTo("group_7_study");
	}

	@Test
	void usesTheFallbackWhenNothingUsableIsLeft() {
		assertThat(handleGenerator.baseHandleFrom("李明")).isEqualTo(HandleGenerator.FALLBACK_HANDLE);
		assertThat(handleGenerator.baseHandleFrom("!!!")).isEqualTo(HandleGenerator.FALLBACK_HANDLE);
	}

	@Test
	void usesTheFallbackWhenTheNameIsTooShort() {
		assertThat(handleGenerator.baseHandleFrom("Al")).isEqualTo(HandleGenerator.FALLBACK_HANDLE);
	}

	@Test
	void shortensLongNamesWithoutLeavingAnUnderscoreAtTheEnd() {
		// Cut at 30 characters, this name ends in "_" ("aaa...a_"), so the underscore must be removed too.
		String handle = handleGenerator.baseHandleFrom("aaaaaaaaaaaaaaaaaaaaaaaaaaaaa bbbb");

		assertThat(handle).isEqualTo("aaaaaaaaaaaaaaaaaaaaaaaaaaaaa");
		assertThat(handle.length()).isLessThanOrEqualTo(HandleGenerator.MAX_LENGTH);
	}

	@Test
	void addsANumberToTheEnd() {
		assertThat(handleGenerator.handleWithNumber("alice", 2)).isEqualTo("alice2");
	}

	@Test
	void shortensTheHandleSoTheNumberStillFits() {
		String thirtyCharacterHandle = "abcdefghijabcdefghijabcdefghij";

		String handle = handleGenerator.handleWithNumber(thirtyCharacterHandle, 12);

		assertThat(handle).isEqualTo("abcdefghijabcdefghijabcdefgh12");
		assertThat(handle.length()).isEqualTo(HandleGenerator.MAX_LENGTH);
	}

}
