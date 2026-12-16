import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { ActivatedRoute, Router } from '@angular/router';
import { type NormalizedApiError } from '@core/models/api-error.model';
import { type CreateMonitorRequest, type Monitor } from '@core/models/monitor.model';
import { ToastService } from '@core/services/toast.service';
import { normalizeHttpError } from '@core/utils/api-error.util';
import { RelativeTimePipe } from '@shared/pipes/relative-time.pipe';
import { ConfirmDialogComponent } from '@shared/ui/confirm-dialog/confirm-dialog.component';
import { EmptyStateComponent } from '@shared/ui/empty-state/empty-state.component';
import { finalize } from 'rxjs';
import { MonitorCardComponent } from '../../components/monitor-card/monitor-card.component';
import { MonitorFilterBarComponent } from '../../components/monitor-filter-bar/monitor-filter-bar.component';
import { MonitorFormModalComponent } from '../../components/monitor-form-modal/monitor-form-modal.component';
import { MonitorSummaryBarComponent } from '../../components/monitor-summary-bar/monitor-summary-bar.component';
import { MonitorsStore } from '../../state/monitors.store';

@Component({
  selector: 'app-dashboard-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [
    RelativeTimePipe,
    MonitorSummaryBarComponent,
    MonitorFilterBarComponent,
    MonitorCardComponent,
    MonitorFormModalComponent,
    ConfirmDialogComponent,
    EmptyStateComponent,
  ],
  template: `
    <section class="space-y-6">
      <header class="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 class="text-2xl font-semibold tracking-tight text-white sm:text-3xl">
            Dashboard Principal en Vivo
          </h1>
          <p class="mt-1 text-sm text-text-secondary">
            Monitoreo continuo de endpoints e infraestructura crítica
          </p>
        </div>

        @if (store.lastUpdatedAt(); as updatedAt) {
          <div class="inline-flex items-center gap-1.5 text-xs text-text-secondary">
            <svg
              class="h-3.5 w-3.5 text-text-muted"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              stroke-width="2"
              aria-hidden="true"
            >
              <circle cx="12" cy="12" r="9" />
              <path stroke-linecap="round" d="M12 7v5l3 2" />
            </svg>
            <span>Actualizado {{ updatedAt | relativeTime }}</span>
          </div>
        }
      </header>

      <app-monitor-summary-bar [summary]="store.summary()" />

      @if (store.error(); as loadError) {
        <div
          class="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-red-500/40 bg-red-500/10 px-4 py-3 text-sm text-red-200"
          role="alert"
        >
          <span>{{ loadError }}</span>
          <button
            type="button"
            class="rounded-lg border border-red-400/40 px-3 py-1.5 text-xs font-medium text-red-100 transition hover:bg-red-500/20"
            (click)="store.loadAll()"
          >
            Reintentar
          </button>
        </div>
      }

      @if (store.loading()) {
        <div
          class="grid grid-cols-1 gap-4 md:grid-cols-2 lg:grid-cols-3"
          aria-label="Cargando monitores"
        >
          @for (item of [1, 2, 3, 4, 5, 6]; track item) {
            <div class="h-40 animate-pulse rounded-xl border border-border-subtle bg-surface p-5">
              <div class="h-4 w-2/3 rounded bg-white/10"></div>
              <div class="mt-2 h-3 w-4/5 rounded bg-white/5"></div>
              <div class="mt-10 flex justify-between">
                <div class="h-6 w-24 rounded bg-white/10"></div>
                <div class="h-6 w-20 rounded bg-white/5"></div>
              </div>
            </div>
          }
        </div>
      } @else if (store.monitors().length === 0) {
        <app-empty-state
          title="Todavía no tenés monitores configurados"
          description="Creá tu primer endpoint HTTP/HTTPS para comenzar a verificar disponibilidad, latencia y recibir alertas en tiempo real."
          actionLabel="+ Crear primer monitor"
          (action)="openCreateModal()"
        />
      } @else {
        <app-monitor-filter-bar
          [searchQuery]="store.searchQuery()"
          [activeFilter]="store.statusFilter()"
          (searchChange)="store.setSearchQuery($event)"
          (filterChange)="store.setStatusFilter($event)"
        />

        @if (store.filteredMonitors().length === 0) {
          <app-empty-state
            title="Sin resultados para los filtros actuales"
            description="Probá limpiar la búsqueda o seleccionar otro estado para volver a ver tus monitores."
            actionLabel="Limpiar filtros"
            (action)="store.resetFilters()"
          />
        } @else {
          <div class="grid grid-cols-1 gap-4 md:grid-cols-2 lg:grid-cols-3">
            @for (monitor of store.filteredMonitors(); track monitor.id) {
              <app-monitor-card
                [monitor]="monitor"
                [busy]="store.busyIds().has(monitor.id)"
                (toggleRequested)="onToggleMonitor($event)"
                (editRequested)="openEditModal($event)"
                (deleteRequested)="openDeleteConfirm($event)"
              />
            }
          </div>
        }
      }
    </section>

    @if (formModalOpen()) {
      <app-monitor-form-modal
        [monitor]="editingMonitor()"
        [submitting]="modalSubmitting()"
        [apiError]="modalApiError()"
        (submitted)="onModalSubmitted($event)"
        (closed)="closeFormModal()"
      />
    }

    @if (deletingMonitor(); as target) {
      <app-confirm-dialog
        title="Eliminar monitor"
        [message]="
          '¿Seguro que querés eliminar &quot;' +
          target.name +
          '&quot;? Se borrará también todo su historial de chequeos.'
        "
        confirmLabel="Eliminar"
        [busy]="deleteSubmitting()"
        (confirmed)="onConfirmDelete()"
        (cancelled)="closeDeleteConfirm()"
      />
    }
  `,
})
export class DashboardPageComponent {
  protected readonly store = inject(MonitorsStore);
  private readonly toastService = inject(ToastService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);

  protected readonly formModalOpen = signal(false);
  protected readonly editingMonitor = signal<Monitor | null>(null);
  protected readonly modalSubmitting = signal(false);
  protected readonly modalApiError = signal<NormalizedApiError | null>(null);

  protected readonly deletingMonitor = signal<Monitor | null>(null);
  protected readonly deleteSubmitting = signal(false);

  constructor() {
    this.store.ensureInitialized();

    this.route.queryParamMap.pipe(takeUntilDestroyed()).subscribe((params) => {
      if (params.get('create') === '1') {
        this.openCreateModal();
        void this.router.navigate([], {
          relativeTo: this.route,
          queryParams: { create: null },
          queryParamsHandling: 'merge',
          replaceUrl: true,
        });
      }
    });
  }

  protected openCreateModal(): void {
    this.editingMonitor.set(null);
    this.modalApiError.set(null);
    this.formModalOpen.set(true);
  }

  protected openEditModal(monitor: Monitor): void {
    this.editingMonitor.set(monitor);
    this.modalApiError.set(null);
    this.formModalOpen.set(true);
  }

  protected closeFormModal(): void {
    if (!this.modalSubmitting()) {
      this.formModalOpen.set(false);
      this.editingMonitor.set(null);
      this.modalApiError.set(null);
    }
  }

  protected onModalSubmitted(payload: CreateMonitorRequest): void {
    if (this.modalSubmitting()) {
      return;
    }

    this.modalSubmitting.set(true);
    this.modalApiError.set(null);

    const editing = this.editingMonitor();
    const request$ = editing ? this.store.update(editing.id, payload) : this.store.create(payload);

    request$.pipe(finalize(() => this.modalSubmitting.set(false))).subscribe({
      next: () => {
        this.formModalOpen.set(false);
        this.editingMonitor.set(null);
      },
      error: (err: unknown) => {
        this.modalApiError.set(normalizeHttpError(err));
      },
    });
  }

  protected onToggleMonitor(monitor: Monitor): void {
    this.store.toggle(monitor.id);
  }

  protected openDeleteConfirm(monitor: Monitor): void {
    this.deletingMonitor.set(monitor);
  }

  protected closeDeleteConfirm(): void {
    if (!this.deleteSubmitting()) {
      this.deletingMonitor.set(null);
    }
  }

  protected onConfirmDelete(): void {
    const target = this.deletingMonitor();
    if (!target || this.deleteSubmitting()) {
      return;
    }

    this.deleteSubmitting.set(true);
    this.store
      .delete(target.id)
      .pipe(finalize(() => this.deleteSubmitting.set(false)))
      .subscribe({
        next: () => {
          this.deletingMonitor.set(null);
        },
        error: (err: unknown) => {
          this.toastService.error(normalizeHttpError(err).message);
        },
      });
  }
}
