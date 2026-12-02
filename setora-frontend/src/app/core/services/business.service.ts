import { Injectable, signal } from '@angular/core';
import { Business } from '../models/business.model';

const INITIAL_OWNED_BUSINESSES: Business[] = [
  {
    id: 1,
    ownerId: 101,
    name: 'Studio Armonia Cluj-Napoca',
    slug: 'studio-armonia-cluj-napoca',
    description: 'A modern salon offering premium hair styling and professional treatments.',
    email: 'contact1@setora.test',
    phone: '+40 726 400 100',
    timezone: 'Europe/Bucharest',
    createdAt: '2025-01-15T10:00:00Z',
    category: { id: 1, name: 'Hair Salon' },
    location: {
      locationName: 'Cluj-Napoca',
      address: 'Str. Memorandumului 10',
      latitude: 46.7694,
      longitude: 23.5899,
    },
    photoUrls: ['assets/mock/studio-armonia.jpg'],
    thumbnailUrl: 'assets/mock/studio-armonia.jpg',
    tags: ['HAIRSTYLE', 'STYLING'],
  },
  {
    id: 2,
    ownerId: 101,
    name: 'Studio Armonia Bucuresti',
    slug: 'studio-armonia-bucuresti',
    description: 'A modern salon offering premium hair styling and professional treatments.',
    email: 'contact2@setora.test',
    phone: '+40 721 400 101',
    timezone: 'Europe/Bucharest',
    createdAt: '2025-02-20T09:00:00Z',
    category: { id: 1, name: 'Hair Salon' },
    location: {
      locationName: 'Bucuresti',
      address: 'Calea Victoriei 22',
      latitude: 44.4268,
      longitude: 26.1025,
    },
    photoUrls: ['assets/mock/aura-beauty.jpg'],
    thumbnailUrl: 'assets/mock/aura-beauty.jpg',
    tags: ['HAIRSTYLE', 'MANICURE'],
  },
  {
    id: 3,
    ownerId: 101,
    name: 'Studio Armonia Brasov',
    slug: 'studio-armonia-brasov',
    description: 'A modern salon offering premium hair styling and professional treatments.',
    email: 'contact3@setora.test',
    phone: '+40 726 800 102',
    timezone: 'Europe/Bucharest',
    createdAt: '2025-03-10T08:00:00Z',
    category: { id: 1, name: 'Hair Salon' },
    location: {
      locationName: 'Brasov',
      address: 'Str. Republicii 14',
      latitude: 45.6579,
      longitude: 25.6012,
    },
    photoUrls: ['assets/mock/atelier-gentleman.jpg'],
    thumbnailUrl: 'assets/mock/atelier-gentleman.jpg',
    tags: ['BARBER', 'STYLING'],
  },
  {
    id: 4,
    ownerId: 101,
    name: 'Studio Armonia Sibiu',
    slug: 'studio-armonia-sibiu',
    description: 'A modern salon offering premium hair styling and professional treatments.',
    email: 'contact4@setora.test',
    phone: '+40 726 900 103',
    timezone: 'Europe/Bucharest',
    createdAt: '2025-04-05T11:00:00Z',
    category: { id: 3, name: 'Fitness Studio' },
    location: {
      locationName: 'Sibiu',
      address: 'Str. Nicolae Balcescu 18',
      latitude: 45.7983,
      longitude: 24.1256,
    },
    photoUrls: ['assets/mock/forma-fitness.jpg'],
    thumbnailUrl: 'assets/mock/forma-fitness.jpg',
    tags: ['PERSONAL_TRAINING'],
  },
  {
    id: 5,
    ownerId: 101,
    name: 'Studio Armonia Timisoara',
    slug: 'studio-armonia-timisoara',
    description: 'A modern salon offering premium hair styling and professional treatments.',
    email: 'contact5@setora.test',
    phone: '+40 725 600 104',
    timezone: 'Europe/Bucharest',
    createdAt: '2025-05-01T10:00:00Z',
    category: { id: 3, name: 'Fitness Studio' },
    location: {
      locationName: 'Timisoara',
      address: 'Piata Unirii 7',
      latitude: 45.7489,
      longitude: 21.2087,
    },
    photoUrls: ['assets/mock/flow-pilates.jpg'],
    thumbnailUrl: 'assets/mock/flow-pilates.jpg',
    tags: ['YOGA'],
  },
  {
    id: 6,
    ownerId: 101,
    name: 'Studio Armonia Oradea',
    slug: 'studio-armonia-oradea',
    description: 'A modern salon offering premium hair styling and professional treatments.',
    email: 'contact6@setora.test',
    phone: '+40 725 900 105',
    timezone: 'Europe/Bucharest',
    createdAt: '2025-06-15T09:00:00Z',
    category: { id: 1, name: 'Hair Salon' },
    location: {
      locationName: 'Oradea',
      address: 'Str. Republicii 5',
      latitude: 47.0722,
      longitude: 21.9218,
    },
    photoUrls: [],
    thumbnailUrl: null,
    tags: ['HAIRSTYLE'],
  },
  {
    id: 7,
    ownerId: 101,
    name: 'Studio Armonia Iasi',
    slug: 'studio-armonia-iasi',
    description: 'A modern salon offering premium hair styling and professional treatments.',
    email: 'contact7@setora.test',
    phone: '+40 723 200 106',
    timezone: 'Europe/Bucharest',
    createdAt: '2025-07-20T10:00:00Z',
    category: { id: 1, name: 'Hair Salon' },
    location: {
      locationName: 'Iasi',
      address: 'Bd. Stefan cel Mare 33',
      latitude: 47.1585,
      longitude: 27.6014,
    },
    photoUrls: [],
    thumbnailUrl: null,
    tags: ['STYLING'],
  },
];

@Injectable({ providedIn: 'root' })
export class BusinessService {
  readonly current = signal<Business | null>(null);
  readonly ownedBusinesses = signal<Business[]>(INITIAL_OWNED_BUSINESSES);

  setCurrent(business: Business | null): void {
    this.current.set(business);
  }

  getOwnedById(id: number): Business | null {
    return this.ownedBusinesses().find((b) => b.id === id) ?? null;
  }

  updateOwnedBusiness(id: number, updated: Omit<Business, 'id' | 'ownerId' | 'createdAt'>): void {
    this.ownedBusinesses.update((list) =>
      list.map((b) => (b.id === id ? { ...b, ...updated } : b)),
    );
    const current = this.current();
    if (current && current.id === id) {
      this.current.set({ ...current, ...updated });
    }
  }
}
