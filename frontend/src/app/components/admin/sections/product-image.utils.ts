export function isHttpsImageUrl(value: string): boolean {
  if (!value.startsWith('https://')) return false;
  try {
    const parsed = new URL(value);
    return parsed.protocol === 'https:' && Boolean(parsed.hostname) && !parsed.username && !parsed.password;
  } catch {
    return false;
  }
}

export function productImageError(imageUrl: string, galleryUrls: readonly string[]): string | null {
  if (imageUrl && !isHttpsImageUrl(imageUrl)) return 'Image URL must be a valid HTTPS URL.';
  if (galleryUrls.length > 8) return 'Use at most 8 gallery images.';
  if (galleryUrls.some((url) => !isHttpsImageUrl(url))) return 'Every gallery URL must be a valid HTTPS URL.';
  return null;
}
