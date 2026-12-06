import type {
  ApiResponse,
  AuthResponse,
  DocumentHistory,
  DocumentMetadata,
  DocumentSummaryStats,
  NotificationItem,
  PagedResponse,
  UserResponse,
} from '../types/api';

const BASE_URL = import.meta.env.VITE_API_BASE_URL || '';

const ACCESS_TOKEN_KEY = 'dokit_access_token';
const REFRESH_TOKEN_KEY = 'dokit_refresh_token';
const USER_KEY = 'dokit_user';

export const tokenStorage = {
  getAccessToken: () => localStorage.getItem(ACCESS_TOKEN_KEY),
  getRefreshToken: () => localStorage.getItem(REFRESH_TOKEN_KEY),
  getUser: (): UserResponse | null => {
    const raw = localStorage.getItem(USER_KEY);
    if (!raw) return null;
    try {
      return JSON.parse(raw) as UserResponse;
    } catch {
      return null;
    }
  },
  saveSession: (auth: AuthResponse) => {
    localStorage.setItem(ACCESS_TOKEN_KEY, auth.accessToken);
    localStorage.setItem(REFRESH_TOKEN_KEY, auth.refreshToken);
    if (auth.user) {
      localStorage.setItem(USER_KEY, JSON.stringify(auth.user));
    }
  },
  clear: () => {
    localStorage.removeItem(ACCESS_TOKEN_KEY);
    localStorage.removeItem(REFRESH_TOKEN_KEY);
    localStorage.removeItem(USER_KEY);
  },
};

let refreshPromise: Promise<boolean> | null = null;

async function tryRefreshToken(): Promise<boolean> {
  if (refreshPromise) return refreshPromise;
  const refreshToken = tokenStorage.getRefreshToken();
  if (!refreshToken) return false;

  refreshPromise = (async () => {
    try {
      const res = await fetch(`${BASE_URL}/api/auth/refresh`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ refreshToken }),
      });
      if (!res.ok) return false;
      const body = (await res.json()) as ApiResponse<AuthResponse>;
      if (body.success && body.data) {
        tokenStorage.saveSession(body.data);
        return true;
      }
      return false;
    } catch {
      return false;
    } finally {
      refreshPromise = null;
    }
  })();

  return refreshPromise;
}

async function request<T>(path: string, options: RequestInit = {}, retry = true): Promise<T> {
  const headers = new Headers(options.headers);
  const token = tokenStorage.getAccessToken();
  if (token) {
    headers.set('Authorization', `Bearer ${token}`);
  }
  if (!(options.body instanceof FormData) && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }

  const response = await fetch(`${BASE_URL}${path}`, { ...options, headers });

  if (response.status === 401 && retry && !path.startsWith('/api/auth/')) {
    const refreshed = await tryRefreshToken();
    if (refreshed) {
      return request<T>(path, options, false);
    }
    tokenStorage.clear();
    window.dispatchEvent(new Event('dokit:unauthorized'));
  }

  const contentType = response.headers.get('content-type') || '';
  if (!contentType.includes('application/json')) {
    if (!response.ok) {
      throw new Error(`Request failed (${response.status})`);
    }
    return (await response.text()) as unknown as T;
  }

  const payload = (await response.json()) as ApiResponse<T>;
  if (!response.ok || !payload.success) {
    throw new Error(payload.error || payload.message || `Error ${response.status}`);
  }
  return payload.data;
}

export const authApi = {
  register: (email: string, password: string, fullName: string) =>
    request<AuthResponse>('/api/auth/register', {
      method: 'POST',
      body: JSON.stringify({ email, password, fullName }),
    }),

  login: (email: string, password: string) =>
    request<AuthResponse>('/api/auth/login', {
      method: 'POST',
      body: JSON.stringify({ email, password }),
    }),

  logout: async () => {
    try {
      await request<void>('/api/auth/logout', { method: 'POST' }, false);
    } finally {
      tokenStorage.clear();
    }
  },

  me: () => request<UserResponse>('/api/auth/me'),
};

export const documentApi = {
  upload: (file: File) => {
    const formData = new FormData();
    formData.append('file', file);
    return request<{ documentId: string; fileName: string; status: string }>('/api/documents/upload', {
      method: 'POST',
      body: formData,
    });
  },

  list: (params: { status?: string; search?: string; page?: number; size?: number } = {}) => {
    const query = new URLSearchParams();
    if (params.status && params.status !== 'ALL') query.set('status', params.status);
    if (params.search) query.set('search', params.search);
    query.set('page', String(params.page ?? 0));
    query.set('size', String(params.size ?? 12));
    return request<PagedResponse<DocumentMetadata>>(`/api/documents?${query.toString()}`);
  },

  summary: () => request<DocumentSummaryStats>('/api/documents/summary'),

  get: (id: string) => request<DocumentMetadata>(`/api/documents/${id}`),

  history: (id: string) => request<DocumentHistory[]>(`/api/documents/${id}/history`),

  extractedText: (id: string) => request<string>(`/api/documents/${id}/text`),

  retry: (id: string) =>
    request<{ documentId: string; status: string }>(`/api/documents/${id}/retry`, {
      method: 'POST',
    }),

  remove: (id: string) =>
    request<void>(`/api/documents/${id}`, {
      method: 'DELETE',
    }),

  downloadReport: async (id: string, fileName: string) => {
    const token = tokenStorage.getAccessToken();
    const res = await fetch(`${BASE_URL}/api/documents/${id}/report`, {
      headers: token ? { Authorization: `Bearer ${token}` } : {},
    });
    if (!res.ok) {
      throw new Error('Report is not ready or failed to download');
    }
    const blob = await res.blob();
    const url = window.URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `dokit-report-${fileName.replace(/\.[^/.]+$/, '')}.pdf`;
    document.body.appendChild(a);
    a.click();
    a.remove();
    window.URL.revokeObjectURL(url);
  },
};

export const notificationApi = {
  list: () => request<NotificationItem[]>('/api/notifications'),
  unreadCount: () => request<number>('/api/notifications/unread/count'),
  markRead: (id: string) => request<NotificationItem>(`/api/notifications/${id}/read`, { method: 'PUT' }),
  markAllRead: () => request<void>('/api/notifications/read-all', { method: 'PUT' }),
};
