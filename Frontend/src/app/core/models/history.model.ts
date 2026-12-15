import { type MonitorStatus } from './monitor.model';

export interface CheckResult {
  readonly id: string;
  readonly monitorId: string;
  readonly status: MonitorStatus;
  readonly httpStatusCode: number | null;
  readonly latencyMs: number | null;
  readonly errorMessage: string | null;
  readonly checkedAt: string;
}

export interface HistorySummary {
  readonly monitorId: string;
  readonly uptimePercentage: number;
  readonly averageLatencyMs: number;
  readonly totalChecks: number;
  readonly checks: readonly CheckResult[];
}
