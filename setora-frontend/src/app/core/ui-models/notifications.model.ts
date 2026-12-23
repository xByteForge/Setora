export type NotificationKind =
  | 'BOOKING_CONFIRMED'
  | 'BOOKING_CANCELLED'
  | 'REMINDER'
  | 'BOOKING_UPDATED'
  | 'REVIEW_RECEIVED'
  | 'EMPLOYMENT_CHANGED'
  | 'REFUND_RECEIVED'
  | 'BUSINESS_TRANSFER';

export type DeliveryChannel = 'EMAIL' | 'SMS';

export type NotificationIcon =
  | 'star'
  | 'calendar-plus'
  | 'calendar-edit'
  | 'calendar-x'
  | 'bell'
  | 'user-plus'
  | 'undo'
  | 'transfer'
  | 'history';

/** Ordinea din backend, folosită în tabelul de preferințe. */
export const NOTIFICATION_KINDS: NotificationKind[] = [
  'BOOKING_CONFIRMED',
  'BOOKING_CANCELLED',
  'REMINDER',
  'BOOKING_UPDATED',
  'REVIEW_RECEIVED',
  'EMPLOYMENT_CHANGED',
  'REFUND_RECEIVED',
  'BUSINESS_TRANSFER',
];

/** Canalele externe. IN_APP nu apare: notificările din aplicație sunt mereu active. */
export const DELIVERY_CHANNELS: DeliveryChannel[] = ['EMAIL', 'SMS'];

const ICON_BY_KIND: Record<NotificationKind, NotificationIcon> = {
  BOOKING_CONFIRMED: 'calendar-plus',
  BOOKING_CANCELLED: 'calendar-x',
  REMINDER: 'bell',
  BOOKING_UPDATED: 'calendar-edit',
  REVIEW_RECEIVED: 'star',
  EMPLOYMENT_CHANGED: 'user-plus',
  REFUND_RECEIVED: 'undo',
  BUSINESS_TRANSFER: 'transfer',
};

/** Forma NotificationResponseDto din backend. */
export interface NotificationItem {
  id: number;
  kind: string;
  title: string;
  body: string;
  createdAt: string;
  read: boolean;
  /** Id-ul obiectului din notificare (ex. cererea de transfer), dacă există. */
  referenceId?: number | null;
}

export interface NotificationPage {
  content: NotificationItem[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
}

/** Forma NotificationPreferenceDto din backend. */
export interface NotificationPreference {
  kind: string;
  channel: string;
  enabled: boolean;
}

export const PREVIEW_SIZE = 4;
export const PAGE_SIZE = 10;

/** Eticheta de pe clopoțel: nimic pentru 0, numărul pentru 1–5, „5+” peste 5. */
export function badgeLabel(unread: number): string | null {
  if (unread <= 0) return null;
  return unread > 5 ? '5+' : String(unread);
}

/** Iconița pentru un tip. Tipurile necunoscute primesc o iconiță generică. */
export function iconFor(kind: string): NotificationIcon {
  return (ICON_BY_KIND as Record<string, NotificationIcon>)[kind] ?? 'history';
}

/** Pagina deschisă la click pe notificare, sau null dacă tipul nu are una. */
export function linkFor(item: NotificationItem): string | null {
  if (item.kind === 'BUSINESS_TRANSFER' && item.referenceId != null) {
    return `/business-transfers/${item.referenceId}`;
  }
  return null;
}
