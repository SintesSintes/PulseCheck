import { DecimalPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, inject, input, signal } from '@angular/core';
import { takeUntilDestroyed, toObservable } from '@angular/core/rxjs-interop';
import { Router, RouterLink } from '@angular/router';
import { type NormalizedApiError } from '@core/models/api-error.model';
import { type HistorySummary } from '@core/models/history.model';
import { type CreateMonitorRequest, type Monitor } from '@core/models/monitor.model';
import { MonitorService } from '@core/services/monitor.service';
import { SseService } from '@core/services/sse.service';
import { ToastService } from '@core/services/toast.service';
import { normalizeHttpError } from '@core/utils/api-error.util';
import { resolveDisplayStatus } from '@core/utils/monitor-status.util';
import { LatencyPipe } from '@shared/pipes/latency.pipe';
import { RelativeTimePipe } from '@shared/pipes/relative-time.pipe';
import { ConfirmDialogComponent } from '@shared/ui/confirm-dialog/confirm-dialog.component';
import { StatusBadgeComponent } from '@shared/ui/status-badge/status-badge.component';
import { catchError, combineLatest, filter, finalize, forkJoin, of, switchMap } from 'rxjs';
import { CheckHistoryTableComponent } from '../../components/check-history-table/check-history-table.component';
import { LatencyChartComponent } from '../../components/latency-chart/latency-chart.component';
import { MonitorFormModalComponent } from '../../components/monitor-form-modal/monitor-form-modal.component';
import { MonitorsStore } from '../../state/monitors.store';

@Component({
  selector: 'app-monitor-detail-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [
    RouterLink,
    DecimalPipe,
    StatusBadgeComponent,
    LatencyPipe,
    RelativeTimePipe,
    LatencyChartComponent,
    CheckHistoryTableComponent,
    MonitorFormModalComponent,
    ConfirmDialogComponent,
  ],
  template: `
    <section class="space-y-6">
      <div>
        <a
          routerLink="/monitors"
          class="inline-flex items-center gap-1.5 text-sm font-medium text-text-secondary transition hover:text-white"
        >
          <span aria-hidden="true">←</span>
          <span>Volver al dashboard</span>
        </a>
      </div>

      @if (loading()) {
        <div class="space-y-4">
          <div class="h-28 animate-pulse rounded-xl border border-border-subtle bg-surface"></div>
          <div class="grid grid-cols-1 gap-4 sm:grid-cols-3">
            <div class="h-24 animate-pulse rounded-xl border border-border-subtle bg-surface"></div>
            <div class="h-24 animate-pulse rounded-xl border border-border-subtle bg-surface"></div>
            <div class="h-24 animate-pulse rounded-xl border border-border-subtle bg-surface"></div>
          </div>
          <div class="h-72 animate-pulse rounded-xl border border-border-subtle bg-surface"></div>
        </div>
      } @else if (error(); as errMessage) {
        <div
          class="rounded-xl border border-red-500/40 bg-red-500/10 p-6 text-sm text-red-200"
          role="alert"
        >
          <p class="font-semibold text-red-100">No pudimos cargar el detalle del monitor</p>
          <p class="mt-1">{{ errMessage }}</p>
        </div>
      } @else if (monitor(); as current) {
        <header
          class="flex flex-col gap-4 rounded-xl border border-border-subtle bg-surface p-6 lg:flex-row lg:items-center lg:justify-between"
        >
          <div class="min-w-0 space-y-2">
            <div class="flex flex-wrap items-center gap-3">
              <h1 class="truncate text-2xl font-semibold text-white">{{ current.name }}</h1>
              @if (displayStatus(); as status) {
                <app-status-badge [status]="status" />
              }
            </div>
            <p class="truncate font-mono text-xs text-text-secondary sm:text-sm">
              {{ current.url }}
            </p>
            <div class="flex flex-wrap gap-x-5 gap-y-1 text-xs text-text-muted">
              <span>Intervalo: {{ current.intervalSeconds }} s</span>
              <span>Timeout: {{ current.timeoutMs }} ms</span>
              <span>HTTP esperado: {{ current.expectedStatusCode }}</span>
              <span>Último chequeo: {{ current.lastCheckedAt | relativeTime }}</span>
            </div>
          </div>

          <div class="flex flex-wrap items-center gap-2">
            <select
              aria-label="Cantidad de muestras de historial"
              [value]="historyLimit()"
              (change)="onLimitChange($event)"
              class="rounded-lg border border-border-default bg-input-bg px-3 py-2 text-xs font-medium text-text-primary focus:border-accent focus:outline-none"
            >
              <option value="20">Últimos 20</option>
              <option value="50">Últimos 50</option>
              <option value="100">Últimos 100</option>
            </select>

            <button
              type="button"
              class="rounded-lg border border-border-default bg-surface-elevated px-3.5 py-2 text-xs font-medium text-text-primary transition hover:border-white/25 disabled:opacity-50"
              [disabled]="actionBusy()"
              (click)="onToggle()"
            >
              {{ current.active ? 'Pausar' : 'Reanudar' }}
            </button>

            <button
              type="button"
              class="rounded-lg border border-border-default bg-surface-elevated px-3.5 py-2 text-xs font-medium text-text-primary transition hover:border-white/25"
              (click)="openEditModal()"
            >
              Editar
            </button>

            <button
              type="button"
              class="rounded-lg border border-red-500/30 bg-red-500/10 px-3.5 py-2 text-xs font-medium text-red-300 transition hover:bg-red-500/20"
              (click)="confirmDeleteOpen.set(true)"
            >
              Eliminar
            </button>
          </div>
        </header>

        @if (history(); as summary) {
          <section class="grid grid-cols-1 gap-4 sm:grid-cols-3">
            <article class="rounded-xl border border-border-subtle bg-surface p-5">
              <p class="text-xs text-text-secondary">Uptime</p>
              <p class="mt-2 text-3xl font-semibold text-emerald-400">
                {{ summary.uptimePercentage | number: '1.1-2' }}%
              </p>
            </article>

            <article class="rounded-xl border border-border-subtle bg-surface p-5">
              <p class="text-xs text-text-secondary">Latencia promedio</p>
              <p class="mt-2 font-mono text-3xl font-semibold text-white">
                {{ summary.averageLatencyMs | latency }}
              </p>
            </article>

            <article class="rounded-xl border border-border-subtle bg-surface p-5">
              <p class="text-xs text-text-secondary">Chequeos analizados</p>
              <p class="mt-2 text-3xl font-semibold text-white">{{ summary.totalChecks }}</p>
            </article>
          </section>

          <app-latency-chart [points]="summary.checks" />
          <app-check-history-table [checks]="summary.checks" />
        }
      }
    </section>

    @if (editModalOpen() && monitor(); as current) {
      <app-monitor-form-modal
        [monitor]="current"
        [submitting]="editSubmitting()"
        [apiError]="editApiError()"
        (submitted)="onEditSubmitted($event)"
        (closed)="closeEditModal()"
      />
    }

    @if (confirmDeleteOpen() && monitor(); as current) {
      <app-confirm-dialog
        title="Eliminar monitor"
        [message]="'¿Seguro que querés eliminar &quot;' + current.name + '&quot;?'"
        confirmLabel="Eliminar"
        [busy]="deleteSubmitting()"
        (confirmed)="onConfirmDelete()"
        (cancelled)="confirmDeleteOpen.set(false)"
      />
    }
  `,
})
export class MonitorDetailPageComponent {
  private readonly monitorService = inject(MonitorService);
  private readonly sseService = inject(SseService);
  private readonly store = inject(MonitorsStore);
  private readonly toastService = inject(ToastService);
  private readonly router = inject(Router);

  readonly id = input.required<string>();

  protected readonly historyLimit = signal(50);
  protected readonly loading = signal(true);
  protected readonly error = signal<string | null>(null);
  protected readonly monitor = signal<Monitor | null>(null);
  protected readonly history = signal<HistorySummary | null>(null);
  protected readonly actionBusy = signal(false);

  protected readonly editModalOpen = signal(false);
  protected readonly editSubmitting = signal(false);
  protected readonly editApiError = signal<NormalizedApiError | null>(null);

  protected readonly confirmDeleteOpen = signal(false);
  protected readonly deleteSubmitting = signal(false);

  protected readonly displayStatus = computed(() => {
    const current = this.monitor();
    return current ? resolveDisplayStatus(current) : null;
  });

  constructor() {
    this.store.ensureInitialized();

    combineLatest([toObservable(this.id), toObservable(this.historyLimit)])
      .pipe(
        switchMap(([monitorId, limit]) => {
          this.loading.set(true);
          this.error.set(null);

          return forkJoin({
            monitor: this.monitorService.findById(monitorId),
            history: this.monitorService.getHistory(monitorId, limit),
          }).pipe(
            catchError((err: unknown) => {
              this.error.set(normalizeHttpError(err).message);
              this.loading.set(false);
              return of(null);
            }),
          );
        }),
        takeUntilDestroyed(),
      )
      .subscribe((result) => {
        if (!result) {
          return;
        }
        this.monitor.set(result.monitor);
        this.history.set(result.history);
        this.store.syncSingleMonitor(result.monitor);
        this.loading.set(false);
      });

    this.sseService.events$
      .pipe(
        filter((event) => event.monitorId === this.id()),
        switchMap((event) => {
          this.monitor.update((current) =>
            current
              ? {
                  ...current,
                  lastStatus: event.status,
                  lastLatencyMs: event.latencyMs,
                  lastCheckedAt: event.checkedAt,
                }
              : current,
          );
          return this.monitorService
            .getHistory(this.id(), this.historyLimit())
            .pipe(catchError(() => of(null)));
        }),
        takeUntilDestroyed(),
      )
      .subscribe((updatedHistory) => {
        if (updatedHistory) {
          this.history.set(updatedHistory);
        }
      });
  }

  protected onLimitChange(event: Event): void {
    const value = Number((event.target as HTMLSelectElement).value);
    if (Number.isFinite(value) && value > 0) {
      this.historyLimit.set(value);
    }
  }

  protected onToggle(): void {
    const current = this.monitor();
    if (!current || this.actionBusy()) {
      return;
    }

    this.actionBusy.set(true);
    this.monitorService
      .toggle(current.id)
      .pipe(finalize(() => this.actionBusy.set(false)))
      .subscribe({
        next: (updated) => {
          this.monitor.set(updated);
          this.store.syncSingleMonitor(updated);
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

  protected openEditModal(): void {
    this.editApiError.set(null);
    this.editModalOpen.set(true);
  }

  protected closeEditModal(): void {
    if (!this.editSubmitting()) {
      this.editModalOpen.set(false);
    }
  }

  protected onEditSubmitted(payload: CreateMonitorRequest): void {
    const current = this.monitor();
    if (!current || this.editSubmitting()) {
      return;
    }

    this.editSubmitting.set(true);
    this.editApiError.set(null);

    this.store
      .update(current.id, payload)
      .pipe(finalize(() => this.editSubmitting.set(false)))
      .subscribe({
        next: (updated) => {
          this.monitor.set(updated);
          this.editModalOpen.set(false);
        },
        error: (err: unknown) => {
          this.editApiError.set(normalizeHttpError(err));
        },
      });
  }

  protected onConfirmDelete(): void {
    const current = this.monitor();
    if (!current || this.deleteSubmitting()) {
      return;
    }

    this.deleteSubmitting.set(true);
    this.store
      .delete(current.id)
      .pipe(finalize(() => this.deleteSubmitting.set(false)))
      .subscribe({
        next: () => {
          this.confirmDeleteOpen.set(false);
          void this.router.navigate(['/monitors']);
        },
        error: (err: unknown) => {
          this.toastService.error(normalizeHttpError(err).message);
        },
      });
  }
}
