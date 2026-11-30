import { ChangeDetectionStrategy, Component, computed, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { TranslocoModule } from '@ngneat/transloco';
import { LucideMapPin, LucidePencil } from '@lucide/angular';
import { PaginationComponent } from '../../core/layout/pagination/pagination.component';
import { Business } from '../../core/models/business.model';
import { UniversalSearchComponent } from '../../core/layout/universal-search/universal-search.component';

const PAGE_SIZE_DEFAULT = 6;

const MOCK_BUSINESSES: Business[] = [
  {
    id: 1,
    ownerId: 101,
    name: 'Studio Armonia Cluj-Napoca',
    slug: 'studio-armonia-cluj-napoca',
    description: 'A modern salon offering premium hair styling and professional treatments.',
    email: 'contact1@setora.test',
    phone: '026400100',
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
    tags: [],
  },
  {
    id: 2,
    ownerId: 101,
    name: 'Studio Armonia Bucuresti',
    slug: 'studio-armonia-bucuresti',
    description: 'A modern salon offering premium hair styling and professional treatments.',
    email: 'contact2@setora.test',
    phone: '021400101',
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
    tags: [],
  },
  {
    id: 3,
    ownerId: 101,
    name: 'Studio Armonia Brasov',
    slug: 'studio-armonia-brasov',
    description: 'A modern salon offering premium hair styling and professional treatments.',
    email: 'contact3@setora.test',
    phone: '026800102',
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
    tags: [],
  },
  {
    id: 4,
    ownerId: 101,
    name: 'Studio Armonia Sibiu',
    slug: 'studio-armonia-sibiu',
    description: 'A modern salon offering premium hair styling and professional treatments.',
    email: 'contact4@setora.test',
    phone: '026900103',
    timezone: 'Europe/Bucharest',
    createdAt: '2025-04-05T11:00:00Z',
    category: { id: 1, name: 'Hair Salon' },
    location: {
      locationName: 'Sibiu',
      address: 'Str. Nicolae Balcescu 18',
      latitude: 45.7983,
      longitude: 24.1256,
    },
    photoUrls: ['assets/mock/forma-fitness.jpg'],
    thumbnailUrl: 'assets/mock/forma-fitness.jpg',
    tags: [],
  },
  {
    id: 5,
    ownerId: 101,
    name: 'Studio Armonia Timisoara',
    slug: 'studio-armonia-timisoara',
    description: 'A modern salon offering premium hair styling and professional treatments.',
    email: 'contact5@setora.test',
    phone: '025600104',
    timezone: 'Europe/Bucharest',
    createdAt: '2025-05-01T10:00:00Z',
    category: { id: 1, name: 'Hair Salon' },
    location: {
      locationName: 'Timisoara',
      address: 'Piata Unirii 7',
      latitude: 45.7489,
      longitude: 21.2087,
    },
    photoUrls: ['assets/mock/flow-pilates.jpg'],
    thumbnailUrl: 'assets/mock/flow-pilates.jpg',
    tags: [],
  },
  {
    id: 6,
    ownerId: 101,
    name: 'Studio Armonia Oradea',
    slug: 'studio-armonia-oradea',
    description: 'A modern salon offering premium hair styling and professional treatments.',
    email: 'contact6@setora.test',
    phone: '025900105',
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
    tags: [],
  },
  {
    id: 7,
    ownerId: 101,
    name: 'Studio Armonia Iasi',
    slug: 'studio-armonia-iasi',
    description: 'A modern salon offering premium hair styling and professional treatments.',
    email: 'contact7@setora.test',
    phone: '023200106',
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
    tags: [],
  },
];

@Component({
  selector: 'app-my-businesses',
  standalone: true,
  imports: [
    RouterLink,
    TranslocoModule,
    PaginationComponent,
    LucideMapPin,
    LucidePencil,
    UniversalSearchComponent,
  ],
  templateUrl: './my-businesses.component.html',
  styleUrl: './my-businesses.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class MyBusinessesComponent {
  readonly allBusinesses = signal<Business[]>(MOCK_BUSINESSES);

  readonly page = signal(1);
  readonly pageSize = signal(PAGE_SIZE_DEFAULT);

  readonly total = computed(() => this.allBusinesses().length);

  readonly pagedBusinesses = computed(() => {
    const start = (this.page() - 1) * this.pageSize();
    return this.allBusinesses().slice(start, start + this.pageSize());
  });

  readonly imageFailed = signal<Set<number>>(new Set());

  getInitials(name: string): string {
    return name
      .split(/\s+/)
      .filter(Boolean)
      .slice(0, 2)
      .map((w) => w[0].toUpperCase())
      .join('');
  }

  onImageError(id: number): void {
    this.imageFailed.update((set) => new Set(set).add(id));
  }

  isImageFailed(id: number): boolean {
    return this.imageFailed().has(id);
  }

  setPage(p: number): void {
    this.page.set(p);
  }

  setPageSize(size: number): void {
    this.pageSize.set(size);
    this.page.set(1);
  }
}
