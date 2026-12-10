import type { PaymentMethod } from '../../core/models/enums/payment-method.model';
import type { ServiceType } from '../../core/models/service-type.model';

export interface ManagedService {
  id: number;
  name: string;
  description: string;
  price: number;
  durationMinutes: number;
  /** TODOPetru review this when you fix employees  */
  active?: boolean;
  paymentMethod?: PaymentMethod;
  type?: ServiceType | null;
}

export interface ManagedEmployee {
  id: number;
  name: string;
  role: string;
  phone: string;
  active: boolean;
  serviceIds: number[];
  servicePrices: Record<number, number>;
}

export const INITIAL_MANAGED_SERVICES: ManagedService[] = [
  {
    id: 1,
    name: 'Tuns & coafat',
    description: 'Tuns, spălat și aranjat',
    price: 150,
    durationMinutes: 60,
  },
  {
    id: 2,
    name: 'Vopsit & coafat',
    description: 'Vopsit într-o singură culoare',
    price: 250,
    durationMinutes: 90,
  },
  {
    id: 3,
    name: 'Tuns & barbă',
    description: 'Tuns și aranjat barba',
    price: 120,
    durationMinutes: 60,
  },
  {
    id: 4,
    name: 'Manichiură',
    description: 'Manichiură clasică',
    price: 100,
    durationMinutes: 60,
  },
  {
    id: 5,
    name: 'Pedichiură',
    description: 'Pedichiură clasică și îngrijire',
    price: 130,
    durationMinutes: 60,
  },
  {
    id: 6,
    name: 'Tratament capilar',
    description: 'Hidratare profundă și regenerare',
    price: 180,
    durationMinutes: 45,
  },
  {
    id: 7,
    name: 'Coafat ocazie',
    description: 'Coafat de seară sau eveniment',
    price: 220,
    durationMinutes: 75,
  },
  {
    id: 8,
    name: 'Stilizare sprâncene',
    description: 'Pensat și vopsit sprâncene',
    price: 85,
    durationMinutes: 30,
  },
  {
    id: 9,
    name: 'Masaj scalp & relaxare',
    description: 'Masaj terapeutic și aromaterapie',
    price: 95,
    durationMinutes: 30,
  },
];

export const INITIAL_MANAGED_EMPLOYEES: ManagedEmployee[] = [
  {
    id: 1,
    name: 'Ana Ionescu',
    role: 'Coafură',
    phone: '0744 123 456',
    active: true,
    serviceIds: [1, 2],
    servicePrices: { 1: 150, 2: 250 },
  },
  {
    id: 2,
    name: 'Mihai Radu',
    role: 'Frizerie',
    phone: '0745 234 567',
    active: true,
    serviceIds: [3],
    servicePrices: { 3: 120 },
  },
  {
    id: 3,
    name: 'Ioana Matei',
    role: 'Îngrijire',
    phone: '0746 345 678',
    active: true,
    serviceIds: [4],
    servicePrices: { 4: 100 },
  },
  {
    id: 4,
    name: 'Elena Popa',
    role: 'Coafură',
    phone: '0747 456 789',
    active: true,
    serviceIds: [1, 6, 7],
    servicePrices: { 1: 150, 6: 180, 7: 220 },
  },
  {
    id: 5,
    name: 'Andrei Stan',
    role: 'Frizerie',
    phone: '0748 567 890',
    active: false,
    serviceIds: [3],
    servicePrices: { 3: 120 },
  },
  {
    id: 6,
    name: 'Maria Dumitru',
    role: 'Îngrijire',
    phone: '0749 678 901',
    active: true,
    serviceIds: [4, 5, 8],
    servicePrices: { 4: 100, 5: 130, 8: 85 },
  },
];

