import { DestroyRef, Injectable, computed, effect, inject, signal, untracked } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import {
  type CreateMonitorRequest,
  type Monitor,
  type MonitorDisplayStatus,
  type UpdateMonitorRequest,
} from '@core/models/monitor.model';
import { type MonitorCheckEvent, type SseConnectionState } from '@core/models/sse.model';
import { MonitorService } from '@core/services/monitor.service';
import { SseService } from '@core/services/sse.service';
import { ToastService } from '@core/services/toast.service';
import { normalizeHttpError } from '@core/utils/api-error.util';
import { resolveDisplayStatus } from '@core/utils/monitor-status.util';
import { type Observable, finalize, tap } from 'rxjs';

export type MonitorStatusFilter = 'ALL' | MonitorDisplayStatus;

export interface MonitorsSummary {
  readonly total: number;
  readonly activeCount: number;
  readonly up: number;
  readonly down: number;
  readonly timeout: number;
  readonly downOrTimeout: number;
  readonly paused: number;
  readonly pending: number;
  readonly upPercentage: string;
}

@Injectable()
export class MonitorsStore {
  private readonly monitorService = inject(MonitorService);
  private readonly sseService = inject(SseService);
  private readonly toastService = inject(ToastService);
  private readonly destroyRef = inject(DestroyRef);

  private readonly _monitors = signal<readonly Monitor[]>([]);
  private readonly _loading = signal(false);
  private readonly _error = signal<string | null>(null);
  private readonly _searchQuery = signal('');
  private readonly _statusFilter = signal<MonitorStatusFilter>('ALL');
  private readonly _lastUpdatedAt = signal<string | null>(null);
  private readonly _busyIds = signal<ReadonlySet<string>>(new Set());

  private initialized = false;
  private previousSseState: SseConnectionState = 'disconnected';

  readonly monitors = this._monitors.asReadonly();
  readonly loading = this._loading.asReadonly();
  readonly error = this._error.asReadonly();
  readonly searchQuery = this._searchQuery.asReadonly();
  readonly statusFilter = this._statusFilter.asReadonly();
  readonly lastUpdatedAt = this._lastUpdatedAt.asReadonly();
  readonly busyIds = this._busyIds.asReadonly();
  readonly connectionState = this.sseService.connectionState;

  readonly summary = computed<MonitorsSummary>(() => {
    const list = this._monitors();
    let up = 0;
    let down = 0;
    let timeout = 0;
    let paused = 0;
    let pending = 0;
    let activeCount = 0;

    for (const monitor of list) {
      if (!monitor.active) {
        paused++;
        continue;
      }

      activeCount++;
      if (monitor.lastStatus === 'UP') {
        up++;
      } else if (monitor.lastStatus === 'DOWN') {
        down++;
      } else if (monitor.lastStatus === 'TIMEOUT') {
        timeout++;
      } else {
        pending++;
      }
    }

    const total = list.length;
    const upPercentage = total === 0 ? '0.0%' : `${((up / total) * 100).toFixed(1)}%`;

    return {
      total,
      activeCount,
      up,
      down,
      timeout,
      downOrTimeout: down + timeout,
      paused,
      pending,
      upPercentage,
    };
  });

  readonly filteredMonitors = computed<readonly Monitor[]>(() => {
    const query = this._searchQuery().trim().toLowerCase();
    const filter = this._statusFilter();

    return this._monitors().filter((monitor) => {
      if (filter !== 'ALL' && resolveDisplayStatus(monitor) !== filter) {
        return false;
      }

      if (!query) {
        return true;
      }

      return (
        monitor.name.toLowerCase().includes(query) || monitor.url.toLowerCase().includes(query)
      );
    });
  });

  readonly hasActiveFilters = computed(
    () => this._searchQuery().trim().length > 0 || this._statusFilter() !== 'ALL',
  );

  constructor() {
    effect(() => {
      const currentState = this.sseService.connectionState();
      const prevState = this.previousSseState;
      this.previousSseState = currentState;

      if (prevState === 'reconnecting' && currentState === 'live') {
        untracked(() => this.refreshSilently());
      }
    });

    this.destroyRef.onDestroy(() => {
      this.sseService.disconnect();
    });
  }

  ensureInitialized(): void {
    if (this.initialized) {
      return;
    }

    this.initialized = true;
    this.loadAll();
    this.sseService.connect();

    this.sseService.events$.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((event) => {
      this.applyCheckEvent(event);
    });
  }

  loadAll(): void {
    this._loading.set(true);
    this._error.set(null);

    this.monitorService.findAll().subscribe({
      next: (items) => {
        this._monitors.set(items);
        this._lastUpdatedAt.set(new Date().toISOString());
        this._loading.set(false);
      },
      error: (err: unknown) => {
        this._error.set(normalizeHttpError(err).message);
        this._loading.set(false);
      },
    });
  }

  refreshSilently(): void {
    this.monitorService.findAll().subscribe({
      next: (items) => {
        this._monitors.set(items);
        this._lastUpdatedAt.set(new Date().toISOString());
      },
      error: () => {
        // La resincronización silenciosa evita interrumpir la vista ante errores transitorios.
      },
    });
  }

  setSearchQuery(query: string): void {
    this._searchQuery.set(query);
  }

  setStatusFilter(filter: MonitorStatusFilter): void {
    this._statusFilter.set(filter);
  }

  resetFilters(): void {
    this._searchQuery.set('');
    this._statusFilter.set('ALL');
  }

  create(payload: CreateMonitorRequest): Observable<Monitor> {
    return this.monitorService.create(payload).pipe(
      tap((created) => {
        this._monitors.update((list) => [created, ...list]);
        this._lastUpdatedAt.set(new Date().toISOString());
        this.toastService.success(`Monitor "${created.name}" creado.`);
      }),
    );
  }

  update(id: string, payload: UpdateMonitorRequest): Observable<Monitor> {
    return this.monitorService.update(id, payload).pipe(
      tap((updated) => {
        this.replaceMonitor(updated);
        this._lastUpdatedAt.set(new Date().toISOString());
        this.toastService.success(`Monitor "${updated.name}" actualizado.`);
      }),
    );
  }

  toggle(id: string): void {
    if (this._busyIds().has(id)) {
      return;
    }

    this.markBusy(id, true);
    this.monitorService
      .toggle(id)
      .pipe(finalize(() => this.markBusy(id, false)))
      .subscribe({
        next: (updated) => {
          this.replaceMonitor(updated);
          this._lastUpdatedAt.set(new Date().toISOString());
          this.toastService.info(
            updated.active
              ? `Monitor "${updated.name}" reanudado.`
              : `Monitor "${updated.name}" pausado.`,
          );
        },
        error: (err: unknown) => {
          this.toastService.error(normalizeHttpError(err).message);
        },
      });
  }

  delete(id: string): Observable<void> {
    this.markBusy(id, true);
    return this.monitorService.delete(id).pipe(
      tap(() => {
        const deleted = this._monitors().find((m) => m.id === id);
        this._monitors.update((list) => list.filter((m) => m.id !== id));
        this._lastUpdatedAt.set(new Date().toISOString());
        this.toastService.success(
          deleted ? `Monitor "${deleted.name}" eliminado.` : 'Monitor eliminado.',
        );
      }),
      finalize(() => this.markBusy(id, false)),
    );
  }

  syncSingleMonitor(monitor: Monitor): void {
    const exists = this._monitors().some((item) => item.id === monitor.id);
    if (exists) {
      this.replaceMonitor(monitor);
    } else {
      this._monitors.update((list) => [monitor, ...list]);
    }
  }

  private applyCheckEvent(event: MonitorCheckEvent): void {
    let matched = false;

    this._monitors.update((list) =>
      list.map((monitor) => {
        if (monitor.id !== event.monitorId) {
          return monitor;
        }
        matched = true;
        return {
          ...monitor,
          lastStatus: event.status,
          lastLatencyMs: event.latencyMs,
          lastCheckedAt: event.checkedAt,
        };
      }),
    );

    if (matched) {
      this._lastUpdatedAt.set(event.checkedAt);
    }
  }

  private replaceMonitor(updated: Monitor): void {
    this._monitors.update((list) =>
      list.map((monitor) => (monitor.id === updated.id ? updated : monitor)),
    );
  }

  private markBusy(id: string, busy: boolean): void {
    this._busyIds.update((current) => {
      const next = new Set(current);
      if (busy) {
        next.add(id);
      } else {
        next.delete(id);
      }
      return next;
    });
  }
}
