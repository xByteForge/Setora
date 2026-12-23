import type { PaymentMethod } from '../../core/models/enums/payment-method.model';
import type { ServiceType } from '../../core/models/service-type.model';

export interface ManagedService {
  id: number;
  name: string;
  description: string;
  price: number;
  durationMinutes: number;
  active?: boolean;
  paymentMethod?: PaymentMethod;
  type?: ServiceType | null;
}

export interface ManagedServiceSaveEvent {
  id: number | null;
  data: {
    name: string;
    description: string;
    price: number;
    durationMinutes: number;
    active: boolean;
    paymentMethod: PaymentMethod;
    serviceTypeId: number | null;
    serviceTypeName: string | null;
  };
}

export interface ManagedEmployee {
  id: number;
  userId: number;
  name: string;
  email: string | null;
  role: string;
  phone: string;
  active: boolean;
  serviceIds: number[];
}

export type EmployeeSaveEvent =
  | {
      id: null;
      userId: number;
      employmentRole: string;
      active: boolean;
      serviceIds: number[];
    }
  | {
      id: number;
      employmentRole: string;
      active: boolean;
      serviceIds: number[];
    };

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
