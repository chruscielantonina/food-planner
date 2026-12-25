import axios from 'axios';
import { AUTH_EXPIRED_EVENT, TOKEN_KEY, clearStoredAuth } from '../utils/authToken';

/**
 * Shared Axios instance used for all requests to the backend.
 * It sends JSON to the address from the `VITE_API_URL` variable, or to the local backend if it is not set.
 * Interceptors add the login token to requests and handle an expired session.
 */
const axiosClient = axios.create({
    baseURL: import.meta.env.VITE_API_URL || 'http://localhost:8080/api',
    headers: {
        'Content-Type': 'application/json',
    },
});

/** Adds the stored JWT to the `Authorization` header of every request, if the user is logged in. */
axiosClient.interceptors.request.use(
    (config) => {
        const token = localStorage.getItem(TOKEN_KEY);
        if (token) {
            config.headers.Authorization = `Bearer ${token}`;
        }
        return config;
    },
    (error) => {
        return Promise.reject(error);
    }
);

/**
 * Clears the stored login data and announces the expired session when the backend answers with 401.
 * Login and registration requests are skipped, because there 401 means incorrect login data.
 * The error is always passed on, so the calling component can handle it.
 */
axiosClient.interceptors.response.use(
    (response) => response,
    (error) => {
        const status = error.response?.status;
        const url: string = error.config?.url ?? '';

        const isAuthRequest = url.includes('/auth/login') || url.includes('/auth/register');

        if (status === 401 && !isAuthRequest) {
            clearStoredAuth();
            window.dispatchEvent(new Event(AUTH_EXPIRED_EVENT));
        }
        return Promise.reject(error);
    }
);

export default axiosClient;
