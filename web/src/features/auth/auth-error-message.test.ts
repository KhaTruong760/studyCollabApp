import { afterEach, describe, expect, it, vi } from "vitest";

import { getAuthErrorMessage } from "@/features/auth/auth-error-message";
import { CognitoError } from "@/lib/auth/cognito";

describe("getAuthErrorMessage", () => {
  afterEach(() => {
    vi.restoreAllMocks();
  });

  it("says the email and password don't match when the password is wrong", () => {
    const error = new CognitoError("NotAuthorizedException", "Incorrect username or password.");

    expect(getAuthErrorMessage(error)).toBe("That email and password don't match.");
  });

  it("asks the user to wait after too many wrong passwords", () => {
    const error = new CognitoError("NotAuthorizedException", "Password attempts exceeded");

    expect(getAuthErrorMessage(error)).toBe("Too many attempts. Wait a few minutes and try again.");
  });

  it("does not blame the password when the app client is set up incorrectly", () => {
    const consoleError = vi.spyOn(console, "error").mockImplementation(() => {});
    const cognitoMessage = "Client abc is configured with secret but SECRET_HASH was not received";
    const error = new CognitoError("NotAuthorizedException", cognitoMessage);

    expect(getAuthErrorMessage(error)).toBe("Something went wrong. Please try again.");
    expect(consoleError).toHaveBeenCalledWith("Cognito refused the request:", cognitoMessage);
  });
});
