/**
 * HTTP-клиент к API gateway.
 * - Добавляет Authorization: Bearer <accessToken>.
 * - При 401 один раз обновляет токены через /auth/refresh и повторяет запрос
 *   (параллельные запросы ждут одного и того же обновления).
 * - Ошибку сервера { code, message } превращает в ApiError с понятным текстом.
 *
 * accessToken живёт только в памяти, refreshToken — в localStorage, чтобы сессия переживала перезагрузку.
 */

const BASE_URL = (import.meta.env.VITE_API_URL as string | undefined) ?? '/api';
const REFRESH_KEY = 'kopilka.refreshToken';

export class ApiError extends Error {
  constructor(
    public readonly status: number,
    public readonly code: string,
    message: string,
  ) {
    super(message);
  }
}

export interface AuthTokens {
  accessToken: string;
  refreshToken: string | null;
}

let accessToken: string | null = null;
let refreshPromise: Promise<boolean> | null = null;
let onSessionExpired: (() => void) | null = null;

function readRefresh(): string | null {
  try {
    return localStorage.getItem(REFRESH_KEY);
  } catch {
    return null;
  }
}

function writeRefresh(token: string | null) {
  try {
    if (token) localStorage.setItem(REFRESH_KEY, token);
    else localStorage.removeItem(REFRESH_KEY);
  } catch {
    /* ignore */
  }
}

export const session = {
  set(tokens: AuthTokens) {
    accessToken = tokens.accessToken;
    if (tokens.refreshToken) writeRefresh(tokens.refreshToken);
  },
  clear() {
    accessToken = null;
    writeRefresh(null);
  },
  hasRefreshToken: () => Boolean(readRefresh()),
  refreshToken: readRefresh,
  /** Вызывается, когда обновить токены не удалось и пользователя нужно разлогинить. */
  onExpired(cb: (() => void) | null) {
    onSessionExpired = cb;
  },
};

const DEFAULT_MESSAGES: Record<number, string> = {
  400: 'Проверьте введённые данные',
  401: 'Сессия истекла, войдите снова',
  403: 'Недостаточно прав для этого действия',
  404: 'Не найдено',
  409: 'Конфликт данных — обновите страницу',
  429: 'Слишком много попыток, подождите минуту',
  503: 'Сервис временно недоступен, попробуйте позже',
};

async function parseError(res: Response): Promise<ApiError> {
  let code = `HTTP_${res.status}`;
  let message = DEFAULT_MESSAGES[res.status] ?? `Ошибка сервера (${res.status})`;
  try {
    const body = await res.json();
    if (body && typeof body === 'object') {
      code = body.code ?? body.error ?? code;
      if (typeof body.message === 'string' && body.message) message = body.message;
    }
  } catch {
    /* тело не JSON */
  }
  return new ApiError(res.status, code, message);
}

async function send(method: string, path: string, body: unknown, withAuth: boolean): Promise<Response> {
  const headers: Record<string, string> = { Accept: 'application/json' };
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  if (withAuth && accessToken) headers.Authorization = `Bearer ${accessToken}`;
  try {
    return await fetch(BASE_URL + path, {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
    });
  } catch {
    throw new ApiError(0, 'NETWORK', 'Сервер недоступен. Проверьте, что backend запущен');
  }
}

/** Обменивает refresh-токен на новую пару. true — успешно. */
export function refreshTokens(): Promise<boolean> {
  if (refreshPromise) return refreshPromise;
  const token = readRefresh();
  if (!token) return Promise.resolve(false);
  refreshPromise = (async () => {
    try {
      const res = await send('POST', '/auth/refresh', { refreshToken: token }, false);
      if (!res.ok) {
        // 401 — токен отозван или просрочен; сеть или 5xx — оставляем токен, попробуем позже
        if (res.status === 401) session.clear();
        return false;
      }
      const data = (await res.json()) as AuthTokens & { user?: unknown };
      session.set(data);
      lastRefreshUser = data.user ?? null;
      return true;
    } catch {
      return false;
    } finally {
      refreshPromise = null;
    }
  })();
  return refreshPromise;
}

/** Пользователь из последнего ответа /auth/refresh (нужен при старте приложения). */
export let lastRefreshUser: unknown = null;

async function request<T>(method: string, path: string, body?: unknown, auth = true): Promise<T> {
  let res = await send(method, path, body, auth);
  if (res.status === 401 && auth) {
    if (await refreshTokens()) {
      res = await send(method, path, body, auth);
    } else {
      session.clear();
      onSessionExpired?.();
    }
  }
  if (!res.ok) throw await parseError(res);
  if (res.status === 204) return undefined as T;
  const text = await res.text();
  return (text ? JSON.parse(text) : undefined) as T;
}

export const http = {
  get: <T>(path: string) => request<T>('GET', path),
  post: <T>(path: string, body?: unknown) => request<T>('POST', path, body ?? {}),
  put: <T>(path: string, body?: unknown) => request<T>('PUT', path, body ?? {}),
  patch: <T>(path: string, body?: unknown) => request<T>('PATCH', path, body ?? {}),
  del: <T>(path: string) => request<T>('DELETE', path),
  /** Публичные эндпоинты (вход, регистрация): без токена и без refresh при 401. */
  publicPost: <T>(path: string, body?: unknown) => request<T>('POST', path, body ?? {}, false),
};

export function errorMessage(e: unknown): string {
  if (e instanceof ApiError) return e.message;
  if (e instanceof Error) return e.message;
  return 'Что-то пошло не так';
}
