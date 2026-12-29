export interface ServiceResponse {
  id: number;
  businessId: number;
  name: string;
  description: string | null;
  price: number;
  durationMinutes: number;
  active: boolean;
  paymentMethod: 'PHYSICAL' | 'ONLINE' | 'PHYSICAL_OR_ONLINE';
}

export interface ServiceOffer {
  id: number;
  name: string;
  description: string;
  durationMinutes: number;
  price: number;
}

export interface EmployeeResponse {
  id: number;
  businessId: number;
  userId: number;
  active: boolean;
  serviceIds: number[];
  name: string;
  employmentRole: string | null;
}

export interface TeamMember {
  id: number;
  name: string;
  roleLabel: string;
  bio: string;
  yearsOfExperience: number | null;
  avatarUrl: string | null;
  serviceIds: number[];
}

export interface Review {
  id: number;
  authorUserId: number;
  authorName: string;
  authorUsername: string | null;
  authorAvatarUrl: string | null;
  rating: number;
  comment: string;
  createdAt: string;
  serviceName: string | null;
  employeeName: string | null;
}

/** Result of GET /api/reviews/{id}/translation; translated is false when the review is already in that language. */
export interface ReviewTranslation {
  reviewId: number;
  sourceLanguage: string | null;
  targetLanguage: string;
  content: string;
  translated: boolean;
}

export interface ReviewPage {
  content: Review[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
}

export interface ReviewSummary {
  average: number;
  total: number;
  distribution: Record<1 | 2 | 3 | 4 | 5, number>;
}

export interface ReviewableBooking {
  id: number;
  serviceId: number;
  serviceName: string;
  employeeId: number;
  employeeName: string;
  start: string;
}

export interface NewReview {
  appointmentId: number;
  rating: number;
  comment: string;
}

export const EMPTY_REVIEW_SUMMARY: ReviewSummary = {
  average: 0,
  total: 0,
  distribution: { 1: 0, 2: 0, 3: 0, 4: 0, 5: 0 },
};
