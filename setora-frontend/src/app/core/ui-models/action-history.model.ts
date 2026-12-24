export type ActionIconName =
  | 'calendar-plus'
  | 'calendar-edit'
  | 'calendar-x'
  | 'star'
  | 'undo'
  | 'user-plus'
  | 'user-x'
  | 'store-plus'
  | 'store-x'
  | 'history';

export type ActionTone = 'ok' | 'danger' | 'info' | 'warn' | 'neutral';

/** Tipurile din backend (ActionType). Trebuie să rămână identice cu enum-ul Java. */
export type ActionType =
  | 'APPOINTMENT_CREATED'
  | 'APPOINTMENT_UPDATED'
  | 'APPOINTMENT_CANCELLED'
  | 'REVIEW_CREATED'
  | 'REFUND_ISSUED'
  | 'BUSINESS_CREATED'
  | 'BUSINESS_UPDATED'
  | 'BUSINESS_DELETED'
  | 'EMPLOYEE_ADDED'
  | 'EMPLOYEE_REMOVED';

export interface ResolvedStyle {
  icon: ActionIconName;
  tone: ActionTone;
  labelKey: string | null;
}

export const TYPE_STYLE: Record<ActionType, ResolvedStyle & { labelKey: string }> = {
  APPOINTMENT_CREATED: {
    icon: 'calendar-plus',
    tone: 'ok',
    labelKey: 'ACTION_HISTORY.TYPES.APPOINTMENT_CREATED',
  },
  APPOINTMENT_UPDATED: {
    icon: 'calendar-edit',
    tone: 'info',
    labelKey: 'ACTION_HISTORY.TYPES.APPOINTMENT_UPDATED',
  },
  APPOINTMENT_CANCELLED: {
    icon: 'calendar-x',
    tone: 'danger',
    labelKey: 'ACTION_HISTORY.TYPES.APPOINTMENT_CANCELLED',
  },
  REVIEW_CREATED: { icon: 'star', tone: 'warn', labelKey: 'ACTION_HISTORY.TYPES.REVIEW_CREATED' },
  REFUND_ISSUED: { icon: 'undo', tone: 'info', labelKey: 'ACTION_HISTORY.TYPES.REFUND_RECEIVED' },
  BUSINESS_CREATED: {
    icon: 'store-plus',
    tone: 'ok',
    labelKey: 'ACTION_HISTORY.TYPES.BUSINESS_CREATED',
  },
  BUSINESS_UPDATED: {
    icon: 'store-plus',
    tone: 'info',
    labelKey: 'ACTION_HISTORY.TYPES.BUSINESS_UPDATED',
  },
  BUSINESS_DELETED: {
    icon: 'store-x',
    tone: 'danger',
    labelKey: 'ACTION_HISTORY.TYPES.BUSINESS_DELETED',
  },
  EMPLOYEE_ADDED: {
    icon: 'user-plus',
    tone: 'ok',
    labelKey: 'ACTION_HISTORY.TYPES.EMPLOYEE_ADDED',
  },
  EMPLOYEE_REMOVED: {
    icon: 'user-x',
    tone: 'danger',
    labelKey: 'ACTION_HISTORY.TYPES.EMPLOYEE_REMOVED',
  },
};

/** Tipurile afișate ca filtre, în ordinea din design. */
export const FILTER_TYPES: ActionType[] = [
  'APPOINTMENT_CREATED',
  'APPOINTMENT_UPDATED',
  'APPOINTMENT_CANCELLED',
  'REVIEW_CREATED',
  'REFUND_ISSUED',
  'BUSINESS_CREATED',
  'BUSINESS_UPDATED',
  'BUSINESS_DELETED',
  'EMPLOYEE_ADDED',
  'EMPLOYEE_REMOVED',
];

const UNKNOWN_STYLE: ResolvedStyle = { icon: 'history', tone: 'neutral', labelKey: null };

export function styleFor(type: string): ResolvedStyle {
  return (TYPE_STYLE as Record<string, ResolvedStyle>)[type] ?? UNKNOWN_STYLE;
}

export interface ActionHistoryItem {
  id: number;
  type: string;
  title: string;
  payload: Record<string, unknown>;
  occurredAt: string;
}

export interface ActionHistoryPage {
  content: ActionHistoryItem[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
}
