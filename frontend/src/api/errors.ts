import axios from 'axios';

/**
 * Extracts the error message from a backend response.
 * The backend returns errors as ProblemDetail (RFC 9457), so the text is in the `detail` field;
 * the `message` field is read for compatibility with default Spring errors.
 *
 * @param err - the error caught during a request
 * @returns the message from the backend, or null if the response does not contain one
 */
export function getBackendErrorMessage(err: unknown): string | null {
    if (!axios.isAxiosError(err)) return null;
    const data = err.response?.data as { detail?: unknown; message?: unknown } | undefined;
    const msg = data?.detail ?? data?.message;
    return typeof msg === 'string' && msg.trim() !== '' ? msg : null;
}
