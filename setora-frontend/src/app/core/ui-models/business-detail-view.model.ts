export interface TeamMember {
  id: number;
  name: string;
  roleLabel: string;
  bio: string;
  yearsOfExperience: number | null;
  avatarUrl: string | null;
}

export interface ServiceEmployee {
  id: number;
  name: string;
}

export interface ServiceOffer {
  id: number;
  name: string;
  description: string;
  durationMinutes: number;
  price: number;
  employees: ServiceEmployee[];
}

export interface Review {
  id: number;
  authorName: string;
  authorUsername: string;
  authorAvatarUrl: string | null;
  rating: number;
  comment: string;
  createdAt: string;
  serviceName: string | null;
  employeeName: string | null;
}

export interface ReviewSummary {
  average: number;
  total: number;
  distribution: Record<1 | 2 | 3 | 4 | 5, number>;
}

export interface NewReview {
  rating: number;
  comment: string;
}

export const EMPTY_REVIEW_SUMMARY: ReviewSummary = {
  average: 0,
  total: 0,
  distribution: { 1: 0, 2: 0, 3: 0, 4: 0, 5: 0 },
};