export interface BusinessLocationRequest {
  locationName: string;
  address: string | null;
  postalCode?: string | null;
  country?: string | null;
  latitude: number;
  longitude: number;
}

export interface CreateBusinessRequest {
  name: string;
  slug: string;
  description: string | null;
  categoryId: number;
  location: BusinessLocationRequest | null;
  phone: string | null;
  email: string;
  timezone: string;
  tags: string[];
  coverPhotoIndex: number | null;
}

export interface UpdateBusinessRequest extends CreateBusinessRequest {
  existingPhotoUrls: string[];
  coverPhotoUrl: string | null;
}

export interface SlugAvailabilityResponse {
  slug: string;
  available: boolean;
}
