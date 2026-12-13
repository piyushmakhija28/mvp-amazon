import { isHttpsImageUrl, productImageError } from './product-image.utils';

describe('product image URL validation', () => {
  it('accepts only complete HTTPS URLs without embedded credentials', () => {
    expect(isHttpsImageUrl('https://example.test/image.png')).toBeTrue();
    expect(isHttpsImageUrl('http://example.test/image.png')).toBeFalse();
    expect(isHttpsImageUrl('https://')).toBeFalse();
    expect(isHttpsImageUrl('https://user@example.test/image.png')).toBeFalse();
  });

  it('allows an optional main image and rejects blank, insecure or excess gallery entries', () => {
    expect(productImageError('', [])).toBeNull();
    expect(productImageError('http://example.test/image.png', [])).not.toBeNull();
    expect(productImageError('', [''])).not.toBeNull();
    expect(productImageError('', Array(9).fill('https://example.test/image.png'))).not.toBeNull();
    expect(productImageError('', ['https://example.test/image.png'])).toBeNull();
  });
});
