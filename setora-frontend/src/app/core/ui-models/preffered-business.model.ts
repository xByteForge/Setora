export interface PreferredBusiness {
  id: number;
  business: {
    id: number;
    name: string;
    slug: string;
    thumbnailUrl: string | null;
    city: string;
    category: string;
    minPrice: number | null;
  };
}
