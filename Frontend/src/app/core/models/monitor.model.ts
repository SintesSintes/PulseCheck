export type MonitorStatus = 'PENDING' | 'UP' | 'DOWN' | 'TIMEOUT';

export type MonitorDisplayStatus = MonitorStatus | 'PAUSED';

export interface Monitor {
  readonly id: string;
  readonly name: string;
  readonly url: string;
  readonly intervalSeconds: number;
  readonly timeoutMs: number;
  readonly expectedStatusCode: number;
  readonly active: boolean;
  readonly lastStatus: MonitorStatus;
  readonly lastLatencyMs: number | null;
  readonly lastCheckedAt: string | null;
  readonly createdAt: string;
  readonly updatedAt: string;
}

export interface CreateMonitorRequest {
  readonly name: string;
  readonly url: string;
  readonly intervalSeconds: number;
  readonly timeoutMs: number;
  readonly expectedStatusCode?: number;
}

export interface UpdateMonitorRequest {
  readonly name: string;
  readonly url: string;
  readonly intervalSeconds: number;
  readonly timeoutMs: number;
  readonly expectedStatusCode?: number;
}
