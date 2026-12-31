import type {
  GenerateRequest,
  GenerateResponse,
  SolveRequest,
  SolveResponse,
  UniqueCheckResponse,
} from './types';

const API_BASE = (import.meta.env.VITE_API_URL as string | undefined)?.replace(/\/+$/, '') || '';

function apiUrl(path: string): string {
  return `${API_BASE}${path}`;
}

async function parseJsonOrThrow<T>(res: Response): Promise<T> {
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    const message = typeof data?.error === 'string' ? data.error : `Request failed (${res.status})`;
    throw new Error(message);
  }
  return data as T;
}

export async function checkHealth(signal?: AbortSignal): Promise<boolean> {
  try {
    const res = await fetch(apiUrl('/api/health'), { signal });
    if (!res.ok) return false;
    const data = await res.json();
    return data?.status === 'ok';
  } catch {
    return false;
  }
}

export async function solvePuzzle(request: SolveRequest): Promise<SolveResponse> {
  const res = await fetch(apiUrl('/api/solve'), {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(request),
  });
  return parseJsonOrThrow<SolveResponse>(res);
}

export async function checkUniqueness(request: SolveRequest): Promise<UniqueCheckResponse> {
  const res = await fetch(apiUrl('/api/check-unique'), {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(request),
  });
  return parseJsonOrThrow<UniqueCheckResponse>(res);
}

export async function generatePuzzle(request: GenerateRequest): Promise<GenerateResponse> {
  const res = await fetch(apiUrl('/api/generate'), {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(request),
  });
  return parseJsonOrThrow<GenerateResponse>(res);
}
