type ProblemDetail = {
  detail?: string;
  errors?: { field: string; message: string }[];
};

export class ApiError extends Error {
  readonly status: number;
  // field name -> message ( 400 Validation)
  readonly fieldErrors: Record<string, string>;
  // on 429, Retry-after header
  readonly retryAfterSeconds: number | null;

  constructor(
    status: number,
    message: string,
    fieldErrors: Record<string, string> = {},
    retryAfterSeconds: number | null = null,
  ) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.fieldErrors = fieldErrors;
    this.retryAfterSeconds = retryAfterSeconds;
  }
}

const NETWORK_ERROR = "Could not reach the server. Please try again.";
const SERVER_ERROR = "Something went wrong. Please try again.";

const FIELD_ALIASES: Record<string, string> = {
  passwordWithinBcryptLimit: "password",
};

export async function apiFetch<T>(
  path: string,
  init: RequestInit = {},
): Promise<T> {
  let response: Response;
  try {
    response = await fetch(path, {
      ...init,
      headers: { "Content-Type": "application/json", ...init.headers },
    });
  } catch {
    throw new ApiError(0, NETWORK_ERROR);
  }

  if (!response.ok) {
    throw await toApiError(response);
  }

  if (response.status === 204) {
    return undefined as T;
  }
  return (await response.json()) as T;
}

async function toApiError(response: Response): Promise<ApiError> {
  let problem: ProblemDetail = {};

  try {
    problem = await response.json();
  } catch {
    // JSON nahi tha (HTML error page ya khaali body)
  }

  const fieldErrors: Record<string, string> = {};
  for (const error of problem.errors ?? []) {
    const field = FIELD_ALIASES[error.field] ?? error.field;
    fieldErrors[field] ??= error.message;
  }

  const retryAfter = Number(response.headers.get("Retry-After"));

  return new ApiError(
    response.status,
    response.status >= 500 ? SERVER_ERROR : (problem.detail ?? SERVER_ERROR),
    fieldErrors,
    retryAfter > 0 ? retryAfter : null,
  );
}
