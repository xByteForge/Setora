import { AbstractControl, ValidationErrors } from '@angular/forms';
import { BusinessCategory } from '../../core/models/business-category.model';

/** Pre-fills the form with the demo data from the design. Set to false for production. */
export const PREFILL_DEMO = false;

export const SECTION_IDS = [
  'section-profile',
  'section-photos',
  'section-contact',
  'section-location',
  'section-verification',
] as const;
export type SectionId = (typeof SECTION_IDS)[number];

export const BUSINESS_CATEGORIES: BusinessCategory[] = [
  { id: 1, name: 'BEAUTY' },
  { id: 2, name: 'HEALTH' },
  { id: 3, name: 'FITNESS' },
  { id: 4, name: 'AUTO' },
];

export const TAG_IDS = [
  'HAIRSTYLE',
  'STYLING',
  'MANICURE',
  'PEDICURE',
  'MASSAGE',
  'BARBER',
  'MAKEUP',
  'FACIAL',
  'SPA',
  'PERSONAL_TRAINING',
  'YOGA',
  'PHYSIOTHERAPY',
  'DENTAL',
  'CAR_WASH',
];

export const MAX_PHOTOS = 10;
export const MAX_PHOTO_BYTES = 8 * 1024 * 1024;
export const ACCEPTED_TYPES = ['image/jpeg', 'image/png', 'image/webp'];

/* ------------------------------------------------------------------ */
/* Helpers                                                             */
/* ------------------------------------------------------------------ */

export function slugify(value: string): string {
  return value
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, '-')
    .replace(/^-+|-+$/g, '')
    .slice(0, 60);
}

const SLUG_PATTERN = /^[a-z0-9]+(?:-[a-z0-9]+)*$/;

export function slugValidator(control: AbstractControl): ValidationErrors | null {
  const value = (control.value as string) ?? '';
  if (!value) return null; // handled by `required`
  if (value.length < 3 || !SLUG_PATTERN.test(value)) return { slugFormat: true };
  return null;
}

/** Inline SVG placeholder so the demo works without image assets. */
export function demoPhoto(top: string, bottom: string, accent: string): string {
  const svg =
    `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 640 300" preserveAspectRatio="xMidYMid slice">` +
    `<defs><linearGradient id="g" x1="0" y1="0" x2="0" y2="1">` +
    `<stop offset="0" stop-color="${top}"/><stop offset="1" stop-color="${bottom}"/></linearGradient></defs>` +
    `<rect width="640" height="300" fill="url(#g)"/>` +
    `<rect x="70" y="30" width="110" height="170" rx="55" fill="#ffffff" opacity=".55"/>` +
    `<rect x="0" y="215" width="640" height="85" fill="#000" opacity=".08"/>` +
    `<rect x="300" y="150" width="120" height="70" rx="26" fill="${accent}"/>` +
    `<rect x="470" y="110" width="90" height="12" rx="6" fill="${accent}" opacity=".7"/>` +
    `<circle cx="560" cy="205" r="26" fill="#3f6b4f" opacity=".8"/></svg>`;
  return 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(svg);
}

export type FieldName =
  | 'name'
  | 'slug'
  | 'description'
  | 'email'
  | 'phoneCode'
  | 'phone'
  | 'country'
  | 'city'
  | 'address'
  | 'postalCode'
  | 'timezone';

export interface PhotoItem {
  id: string;
  src: string;
  name: string;
  objectUrl: boolean;
  file?: File;
}
