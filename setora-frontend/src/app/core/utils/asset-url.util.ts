import { environment } from '../../../environment';

export function resolveAssetUrl(url: string | null | undefined): string | null {
  if (!url) return null;
  if (/^https?:\/\//i.test(url)) return url;
  return `${environment.assetBaseUrl}${url.startsWith('/') ? '' : '/'}${url}`;
}

export function toRelativeAssetUrl(url: string | null | undefined): string | null {
  if (!url) return null;
  if (environment.assetBaseUrl && url.startsWith(environment.assetBaseUrl)) {
    const rest = url.slice(environment.assetBaseUrl.length);
    return rest.startsWith('/') ? rest : `/${rest}`;
  }
  return url;
}

export function resolveBusinessAssets<
  T extends { thumbnailUrl?: string | null; photoUrls?: readonly string[] },
>(item: T): T {
  return {
    ...item,
    ...('thumbnailUrl' in item ? { thumbnailUrl: resolveAssetUrl(item.thumbnailUrl) } : {}),
    ...(Array.isArray(item.photoUrls)
      ? { photoUrls: item.photoUrls.map((url) => resolveAssetUrl(url)!) }
      : {}),
  };
}
