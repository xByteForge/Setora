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
  | 'transfer'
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
  | 'EMPLOYEE_REMOVED'
  | 'REVIEW_DELETED'
  | 'BUSINESS_TRANSFER_REQUESTED'
  | 'BUSINESS_TRANSFER_ACCEPTED'
  | 'BUSINESS_TRANSFER_DECLINED'
  | 'BUSINESS_TRANSFER_CANCELLED';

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
  REVIEW_DELETED: {
    icon: 'undo',
    tone: 'info',
    labelKey: 'ACTION_HISTORY.TYPES.REVIEW_DELETED',
  },
  BUSINESS_TRANSFER_REQUESTED: {
    icon: 'transfer',
    tone: 'info',
    labelKey: 'ACTION_HISTORY.TYPES.BUSINESS_TRANSFER_REQUESTED',
  },
  BUSINESS_TRANSFER_ACCEPTED: {
    icon: 'transfer',
    tone: 'ok',
    labelKey: 'ACTION_HISTORY.TYPES.BUSINESS_TRANSFER_ACCEPTED',
  },
  BUSINESS_TRANSFER_DECLINED: {
    icon: 'transfer',
    tone: 'danger',
    labelKey: 'ACTION_HISTORY.TYPES.BUSINESS_TRANSFER_DECLINED',
  },
  BUSINESS_TRANSFER_CANCELLED: {
    icon: 'transfer',
    tone: 'warn',
    labelKey: 'ACTION_HISTORY.TYPES.BUSINESS_TRANSFER_CANCELLED',
  },
};

/** Un filtru este un tip din backend sau un grup de tipuri (ex. toate transferurile). */
export type FilterKey = ActionType | 'BUSINESS_TRANSFER';

export const FILTER_STYLE: Record<FilterKey, ResolvedStyle & { labelKey: string }> = {
  ...TYPE_STYLE,
  BUSINESS_TRANSFER: {
    icon: 'transfer',
    tone: 'info',
    labelKey: 'ACTION_HISTORY.TYPES.BUSINESS_TRANSFER',
  },
};

/** Tipurile afișate ca filtre, în ordinea din design. */
export const FILTER_TYPES: FilterKey[] = [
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
  'REVIEW_DELETED',
  'BUSINESS_TRANSFER',
];

/** Filtre care cuprind mai multe tipuri din backend. */
const FILTER_GROUPS: Partial<Record<FilterKey, ActionType[]>> = {
  BUSINESS_TRANSFER: [
    'BUSINESS_TRANSFER_REQUESTED',
    'BUSINESS_TRANSFER_ACCEPTED',
    'BUSINESS_TRANSFER_DECLINED',
    'BUSINESS_TRANSFER_CANCELLED',
  ],
};

/** Tipurile trimise la backend pentru un filtru. */
export function typesOf(key: string): string[] {
  return FILTER_GROUPS[key as FilterKey] ?? [key];
}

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
