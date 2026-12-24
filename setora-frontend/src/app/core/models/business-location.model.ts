export interface BusinessLocation {
  locationName: string | null;
  address: string | null;
  postalCode?: string | null;
  country?: string | null;
  latitude: number | null;
  longitude: number | null;
}
