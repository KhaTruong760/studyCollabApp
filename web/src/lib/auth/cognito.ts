// Talks to Amazon Cognito's user pool API straight from the browser.
//
// Sign-up, email confirmation and sign-in do not need AWS credentials, only the app client ID,
// so each call is a plain JSON POST. The "X-Amz-Target" header names the Cognito action to run.
// Reference: https://docs.aws.amazon.com/cognito-user-identity-pools/latest/APIReference/
//
// The user pool must use email as the username, and the app client must have no client secret
// and allow the USER_PASSWORD_AUTH and REFRESH_TOKEN_AUTH flows. See README.md.

const DEFAULT_REGION = "us-east-1";

export type CognitoTokens = {
  accessToken: string;
  idToken: string;
  refreshToken: string;
  // How many seconds the access and ID tokens stay valid.
  expiresInSeconds: number;
};

// Thrown when Cognito rejects a request. "code" is Cognito's error name,
// for example "UsernameExistsException", so the forms can show a friendly message.
export class CognitoError extends Error {
  code: string;

  constructor(code: string, message: string) {
    super(message);
    this.name = "CognitoError";
    this.code = code;
  }
}

export async function signUp(email: string, password: string, displayName: string): Promise<void> {
  await callCognito("SignUp", {
    ClientId: getClientId(),
    Username: email,
    Password: password,
    UserAttributes: [
      { Name: "email", Value: email },
      { Name: "name", Value: displayName },
    ],
  });
}

// Checks the code Cognito emailed to the user after sign-up.
export async function confirmSignUp(email: string, code: string): Promise<void> {
  await callCognito("ConfirmSignUp", {
    ClientId: getClientId(),
    Username: email,
    ConfirmationCode: code,
  });
}

export async function resendConfirmationCode(email: string): Promise<void> {
  await callCognito("ResendConfirmationCode", {
    ClientId: getClientId(),
    Username: email,
  });
}

export async function signIn(email: string, password: string): Promise<CognitoTokens> {
  const response = await callCognito("InitiateAuth", {
    AuthFlow: "USER_PASSWORD_AUTH",
    ClientId: getClientId(),
    AuthParameters: {
      USERNAME: email,
      PASSWORD: password,
    },
  });

  const result = readAuthenticationResult(response);
  if (result.RefreshToken === undefined) {
    throw new CognitoError("MissingRefreshToken", "Cognito did not return a refresh token.");
  }

  return {
    accessToken: result.AccessToken,
    idToken: result.IdToken,
    refreshToken: result.RefreshToken,
    expiresInSeconds: result.ExpiresIn,
  };
}

// Swaps a refresh token for new access and ID tokens. Cognito does not send a new
// refresh token here, so the caller keeps using the one it already has.
export async function refreshTokens(refreshToken: string): Promise<CognitoTokens> {
  const response = await callCognito("InitiateAuth", {
    AuthFlow: "REFRESH_TOKEN_AUTH",
    ClientId: getClientId(),
    AuthParameters: {
      REFRESH_TOKEN: refreshToken,
    },
  });

  const result = readAuthenticationResult(response);

  return {
    accessToken: result.AccessToken,
    idToken: result.IdToken,
    refreshToken: refreshToken,
    expiresInSeconds: result.ExpiresIn,
  };
}

type AuthenticationResult = {
  AccessToken: string;
  IdToken: string;
  RefreshToken?: string;
  ExpiresIn: number;
};

function readAuthenticationResult(response: Record<string, unknown>): AuthenticationResult {
  const result = response.AuthenticationResult as AuthenticationResult | undefined;

  // Cognito answers with a "challenge" instead of tokens when it needs one more step,
  // for example a forced password change. We do not support those yet.
  if (result === undefined) {
    const challengeName = String(response.ChallengeName ?? "unknown");
    throw new CognitoError("UnsupportedChallenge", `Sign-in needs an extra step we don't support yet: ${challengeName}`);
  }

  return result;
}

async function callCognito(action: string, body: object): Promise<Record<string, unknown>> {
  const response = await fetch(getEndpoint(), {
    method: "POST",
    headers: {
      "Content-Type": "application/x-amz-json-1.1",
      "X-Amz-Target": `AWSCognitoIdentityProviderService.${action}`,
    },
    body: JSON.stringify(body),
  });

  const responseBody = (await response.json()) as Record<string, unknown>;

  if (!response.ok) {
    throw toCognitoError(responseBody);
  }

  return responseBody;
}

// Cognito errors look like {"__type": "UsernameExistsException", "message": "..."}.
// Some responses prefix the type with a namespace and "#", so we keep only the part after it.
export function toCognitoError(responseBody: Record<string, unknown>): CognitoError {
  const rawType = String(responseBody.__type ?? "UnknownError");
  const typeParts = rawType.split("#");
  const code = typeParts[typeParts.length - 1];

  const message = String(responseBody.message ?? responseBody.Message ?? "Something went wrong.");

  return new CognitoError(code, message);
}

function getClientId(): string {
  const clientId = process.env.NEXT_PUBLIC_COGNITO_CLIENT_ID;
  if (clientId === undefined || clientId === "") {
    throw new CognitoError("NotConfigured", "NEXT_PUBLIC_COGNITO_CLIENT_ID is not set.");
  }
  return clientId;
}

// NEXT_PUBLIC_COGNITO_ENDPOINT lets local development point at a Cognito emulator instead of AWS.
function getEndpoint(): string {
  const customEndpoint = process.env.NEXT_PUBLIC_COGNITO_ENDPOINT;
  if (customEndpoint !== undefined && customEndpoint !== "") {
    return customEndpoint;
  }

  const region = process.env.NEXT_PUBLIC_COGNITO_REGION ?? DEFAULT_REGION;
  return `https://cognito-idp.${region}.amazonaws.com/`;
}
