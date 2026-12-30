import { CognitoError } from "@/lib/auth/cognito";

// Turns an error from a Cognito call into a sentence we can show under the form.

const WRONG_CREDENTIALS_MESSAGE = "That email and password don't match.";
const TOO_MANY_ATTEMPTS_MESSAGE = "Too many attempts. Wait a few minutes and try again.";

const MESSAGES_BY_CODE: Record<string, string> = {
  UsernameExistsException: "An account with this email already exists. Try signing in instead.",
  InvalidPasswordException: "That password is too weak. Use at least 8 characters with a mix of letters and numbers.",
  UserNotFoundException: WRONG_CREDENTIALS_MESSAGE,
  CodeMismatchException: "That code isn't right. Check the email and try again.",
  ExpiredCodeException: "That code has expired. Send a new one and try again.",
  LimitExceededException: TOO_MANY_ATTEMPTS_MESSAGE,
  TooManyRequestsException: TOO_MANY_ATTEMPTS_MESSAGE,
  InvalidParameterException: "Please check the details you entered.",
  NotConfigured: "Sign-in isn't set up yet. Ask the developer to set the Cognito settings.",
};

const FALLBACK_MESSAGE = "Something went wrong. Please try again.";

// Cognito uses NotAuthorizedException for many different problems: a wrong password, too many
// wrong passwords, a disabled account, or an app client that is set up incorrectly.
// Only the text of the error tells them apart.
function getNotAuthorizedMessage(error: CognitoError): string {
  if (error.message.startsWith("Incorrect username or password")) {
    return WRONG_CREDENTIALS_MESSAGE;
  }

  if (error.message.startsWith("Password attempts exceeded")) {
    return TOO_MANY_ATTEMPTS_MESSAGE;
  }

  // The user can't fix the other causes, so log the real reason for the developer.
  console.error("Cognito refused the request:", error.message);
  return FALLBACK_MESSAGE;
}

export function getAuthErrorMessage(error: unknown): string {
  if (!(error instanceof CognitoError)) {
    // Usually a network problem: Cognito could not be reached.
    return FALLBACK_MESSAGE;
  }

  if (error.code === "NotAuthorizedException") {
    return getNotAuthorizedMessage(error);
  }

  const friendlyMessage = MESSAGES_BY_CODE[error.code];
  if (friendlyMessage !== undefined) {
    return friendlyMessage;
  }

  return FALLBACK_MESSAGE;
}
