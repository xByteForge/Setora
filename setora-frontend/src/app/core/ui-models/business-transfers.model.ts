export type TransferStatus = 'PENDING' | 'ACCEPTED' | 'DECLINED' | 'CANCELLED';

/** Forma BusinessTransferResponseDto din backend. */
export interface BusinessTransfer {
  id: number;
  businessId: number;
  businessName: string;
  fromUserId: number;
  fromUserName: string;
  fromUserEmail: string;
  toUserId: number;
  toUserName: string;
  toUserEmail: string;
  status: TransferStatus;
  createdAt: string;
  resolvedAt: string | null;
}

/** Codul de eroare trimis de backend ({ code, message, fieldErrors }). */
export function errorCodeOf(body: unknown): string | null {
  const code = (body as { code?: unknown } | null)?.code;
  return typeof code === 'string' ? code : null;
}
