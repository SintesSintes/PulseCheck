import { type Monitor, type MonitorDisplayStatus } from '@core/models/monitor.model';

export interface StatusVisualMeta {
  readonly label: string;
  readonly badgeClasses: string;
  readonly dotClasses: string;
}

export const MONITOR_STATUS_META: Readonly<Record<MonitorDisplayStatus, StatusVisualMeta>> = {
  UP: {
    label: 'UP',
    badgeClasses: 'bg-emerald-500/15 text-emerald-400 border-emerald-500/30',
    dotClasses: 'bg-emerald-400',
  },
  DOWN: {
    label: 'DOWN',
    badgeClasses: 'bg-red-500/15 text-red-400 border-red-500/30',
    dotClasses: 'bg-red-400',
  },
  TIMEOUT: {
    label: 'TIMEOUT',
    badgeClasses: 'bg-orange-500/15 text-orange-400 border-orange-500/30',
    dotClasses: 'bg-orange-400',
  },
  PENDING: {
    label: 'PENDING',
    badgeClasses: 'bg-slate-500/15 text-slate-300 border-slate-500/30',
    dotClasses: 'bg-slate-400',
  },
  PAUSED: {
    label: 'PAUSED',
    badgeClasses: 'bg-slate-700/30 text-slate-400 border-slate-600/40',
    dotClasses: 'bg-slate-500',
  },
};

export function resolveDisplayStatus(
  monitor: Pick<Monitor, 'active' | 'lastStatus'>,
): MonitorDisplayStatus {
  if (!monitor.active) {
    return 'PAUSED';
  }
  return monitor.lastStatus;
}
