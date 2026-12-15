import { type MonitorStatus } from './monitor.model';

export type SseConnectionState = 'connecting' | 'live' | 'reconnecting' | 'disconnected';

export interface StreamTicketResponse {
  readonly ticket: string;
  readonly expiresInSeconds: number;
}

export interface MonitorCheckEvent {
  readonly monitorId: string;
  readonly status: MonitorStatus;
  readonly httpStatusCode: number | null;
  readonly latencyMs: number | null;
  readonly checkedAt: string;
}
