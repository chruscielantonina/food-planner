import { clearCalendarDraft } from './calendarDraft';

/** localStorage keys that hold the current session. */
export const TOKEN_KEY = 'jwt_token';
export const ROLE_KEY = 'user_role';

/** Window event fired when the backend rejects the stored token (expired or invalid). */
export const AUTH_EXPIRED_EVENT = 'auth:expired';

/**
 * Reads the expiration time of a JWT (in milliseconds since epoch).
 * Returns null when the token cannot be decoded or has no "exp" claim.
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

/** A token that cannot be decoded is treated as expired. */
export function isTokenExpired(token: string): boolean {
    const expiration = getTokenExpiration(token);
    return expiration === null || expiration <= Date.now();
}

/** Returns the stored token if it is still valid; an expired token is removed together with the role. */
export function getValidStoredToken(): string | null {
    const token = localStorage.getItem(TOKEN_KEY);
    if (!token) return null;

    if (isTokenExpired(token)) {
        clearStoredAuth();
        return null;
    }
    return token;
}

/** Removes the session and data tied to it, such as an unsaved calendar preview. */
export function clearStoredAuth(): void {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(ROLE_KEY);
    clearCalendarDraft();
}