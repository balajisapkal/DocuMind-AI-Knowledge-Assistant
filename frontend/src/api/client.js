import axios from 'axios';

const NETWORK_MESSAGE = 'Cannot reach the server. Check your connection and try again.';
const UNKNOWN_MESSAGE = 'Something went wrong. Please try again.';

/** The only error type that API functions reject with. */
export class ApiRequestError extends Error {
  constructor({ message, status = null, code = 'UNKNOWN', fieldErrors = [] }) {
    super(message);
    this.name = 'ApiRequestError';
    this.status = status;
    this.code = code;
    this.fieldErrors = fieldErrors;
  }
}

export function toApiRequestError(error) {
  const response = error.response;
  if (!response) {
    return new ApiRequestError({ message: NETWORK_MESSAGE, code: 'NETWORK_ERROR' });
  }
  const body = response.data;
  // Proxies can answer with HTML, so use the body only if it has the shared error shape.
  const isApiError = typeof body?.code === 'string' && typeof body?.message === 'string';
  return new ApiRequestError({
    status: response.status,
    message: isApiError ? body.message : UNKNOWN_MESSAGE,
    code: isApiError ? body.code : 'UNKNOWN',
    fieldErrors: (isApiError && body.fieldErrors) || [],
  });
}

// Slightly longer than the backend's 30 s limit, so its error message arrives first.
const apiClient = axios.create({ timeout: 35_000 });

apiClient.interceptors.response.use(
  (response) => response,
  (error) => Promise.reject(toApiRequestError(error)),
);

export default apiClient;
