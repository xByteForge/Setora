export function toMediaUrl(path: string | null | undefined, origin: string): string | null {
  if (!path) return null;
  if (/^https?:\/\//.test(path)) return path;
  return `${origin}${path.startsWith('/') ? path : `/${path}`}`;
}
