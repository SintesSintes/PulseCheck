import { Injectable, computed, inject, signal } from '@angular/core';
import { type Monitor } from '@core/models/monitor.model';
import { MonitorService } from '@core/services/monitor.service';
import { SseService } from '@core/services/sse.service';

export interface MonitorsSummary {
  readonly total: number;
  readonly up: number;
  readonly down: number;
  readonly timeout: number;
  readonly paused: number;
  readonly pending: number;
}

@Injectable()
export class MonitorsStore {
  private readonly monitorService = inject(MonitorService);
  private readonly sseService = inject(SseService);

  private readonly _monitors = signal<readonly Monitor[]>([]);
  private readonly _loading = signal(false);
  private readonly _error = signal<string | null>(null);

  readonly monitors = this._monitors.asReadonly();
  readonly loading = this._loading.asReadonly();
  readonly error = this._error.asReadonly();
  readonly connectionState = this.sseService.connectionState;

  readonly summary = computed<MonitorsSummary>(() => {
    const list = this._monitors();
    let up = 0;
    let down = 0;
    let timeout = 0;
    let paused = 0;
    let pending = 0;

    for (const monitor of list) {
      if (!monitor.active) {
        paused++;
      } else if (monitor.lastStatus === 'UP') {
        up++;
      } else if (monitor.lastStatus === 'DOWN') {
        down++;
      } else if (monitor.lastStatus === 'TIMEOUT') {
        timeout++;
      } else {
        pending++;
      }
    }

    return { total: list.length, up, down, timeout, paused, pending };
  });

  loadAll(): void {
    this._loading.set(true);
    this._error.set(null);
    this.monitorService.findAll().subscribe({
      next: (items) => {
        this._monitors.set(items);
        this._loading.set(false);
      },
      error: () => {
        this._error.set('No se pudieron cargar los monitores.');
        this._loading.set(false);
      },
    });
  }
}
