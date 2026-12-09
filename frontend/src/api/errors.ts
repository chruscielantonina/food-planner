import axios from 'axios';

/**
 * Extracts the error message from a backend response.
 * GlobalExceptionHandler returns ProblemDetail (RFC 9457), so the text is in the "detail" field;
 * the "message" field is still read for compatibility with default Spring errors.
 */
export function getBackendErrorMessage(err: unknown): string | null {
    if (!axios.isAxiosError(err)) return null;
    const data = err.response?.data as { detail?: unknown; message?: unknown } | undefined;
    const msg = data?.detail ?? data?.message;
    return typeof msg === 'string' && msg.trim() !== '' ? msg : null;
}
