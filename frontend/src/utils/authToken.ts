import { clearCalendarDraft } from './calendarDraft';

/** Key of the JWT token in `localStorage`. */
export const TOKEN_KEY = 'jwt_token';
/** Key of the user role in `localStorage`. */
export const ROLE_KEY = 'user_role';

/** Name of the window event sent when the backend rejects the stored token as expired or invalid. */
export const AUTH_EXPIRED_EVENT = 'auth:expired';

/**
 * Reads the expiration time from a JWT token.
 *
 * @param token - the JWT token
 * @returns the time in milliseconds since 1 January 1970, or null when the token cannot be decoded or has no
 * expiration time
 */
export function getTokenExpiration(token: string): number | null {
    try {
        const payloadBase64 = token.split('.')[1];
        const normalized = payloadBase64.replace(/-/g, '+').replace(/_/g, '/');
        const payload = JSON.parse(atob(normalized)) as { exp?: number };
        return typeof payload.exp === 'number' ? payload.exp * 1000 : null;
    } catch {
        return null;
    }
}

/**
 * Checks if a token has expired. A token that cannot be decoded is treated as expired.
 *
 * @param token - the JWT token
 * @returns true when the token can no longer be used
 */
export function isTokenExpired(token: string): boolean {
    const expiration = getTokenExpiration(token);
    return expiration === null || expiration <= Date.now();
}

/**
 * Reads the stored token. An expired token is removed together with the other session data.
 *
 * @returns the token, or null when there is no valid one
 */
export function getValidStoredToken(): string | null {
    const token = localStorage.getItem(TOKEN_KEY);
    if (!token) return null;

    if (isTokenExpired(token)) {
        clearStoredAuth();
        return null;
    }
    return token;
}

/** Removes the token, the role and the unsaved calendar preview from the browser. */
export function clearStoredAuth(): void {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(ROLE_KEY);
    clearCalendarDraft();
}