import { describe, expect, it } from "vitest";

import { toCognitoError } from "@/lib/auth/cognito";

describe("toCognitoError", () => {
  it("uses the error type as the code", () => {
    const error = toCognitoError({ __type: "UsernameExistsException", message: "User already exists" });

    expect(error.code).toBe("UsernameExistsException");
    expect(error.message).toBe("User already exists");
  });

  it("drops the namespace in front of the error type", () => {
    const error = toCognitoError({
      __type: "com.amazonaws.cognito.identity.idp.model#NotAuthorizedException",
      message: "Incorrect username or password.",
    });

    expect(error.code).toBe("NotAuthorizedException");
  });
});
