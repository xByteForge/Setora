
import { BusinessCategory } from '../models/business-category.model';
import { BusinessLocation } from '../models/business-location.model';
import { ServiceResponse } from './business-detail-view.model';

export interface BusinessDetail {
  id: number;
  ownerId: number;
  category: BusinessCategory;
  name: string;
  slug: string;
  description: string | null;
  location: BusinessLocation;
  phone: string | null;
  email: string;
  timezone: string;
  createdAt: string;
  photoUrls: string[];
  thumbnailUrl: string | null;
  tags: string[];
  services: ServiceResponse[];
}