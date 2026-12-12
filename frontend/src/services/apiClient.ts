import { ApiResponse, ApiRequestError, ValidationErrors } from '../types/api';

const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL as string) || '/api';

/** Requests the live SkillLoop API. Demo content never substitutes for a failed request. */
export async function apiRequest<T>(endpoint: string, options: RequestInit = {}): Promise<T> {
  const url = endpoint.startsWith('http')
    ? endpoint
    : `${API_BASE_URL}${endpoint.startsWith('/') ? '' : '/'}${endpoint}`;
  const headers = new Headers(options.headers);
  if (!headers.has('Content-Type') && options.body && !(options.body instanceof FormData)) {
    headers.set('Content-Type', 'application/json');
  }
  const token = localStorage.getItem('auth_token') || localStorage.getItem('token');
  if (token) headers.set('Authorization', `Bearer ${token}`);

  let response: Response;
  try {
    response = await fetch(url, { ...options, headers });
  } catch {
    throw new ApiRequestError(0, 'Cannot reach the SkillLoop server. Check that it is running and try again.');
  }

  let payload: ApiResponse<T> | null = null;
  if (response.headers.get('content-type')?.includes('application/json')) {
    try {
      payload = await response.json() as ApiResponse<T>;
    } catch {
      throw new ApiRequestError(response.status, 'The server returned invalid JSON.');
    }
  }

  if (!response.ok || payload?.success !== true) {
    const validationErrors = response.status === 400 && payload?.data && typeof payload.data === 'object'
      ? payload.data as ValidationErrors
      : undefined;
    throw new ApiRequestError(
      response.status,
      payload?.message || `Request failed (${response.status})`,
      validationErrors,
      payload?.timestamp,
    );
  }
  return payload.data;
}
