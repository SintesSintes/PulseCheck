import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';
import { RouterLink } from '@angular/router';
import { type Monitor, type MonitorDisplayStatus } from '@core/models/monitor.model';
import { resolveDisplayStatus } from '@core/utils/monitor-status.util';
import { LatencyPipe } from '@shared/pipes/latency.pipe';
import { RelativeTimePipe } from '@shared/pipes/relative-time.pipe';
import { StatusBadgeComponent } from '@shared/ui/status-badge/status-badge.component';

const CARD_BORDER_BY_STATUS: Readonly<Record<MonitorDisplayStatus, string>> = {
  UP: 'border-emerald-500/25 hover:border-emerald-400/50',
  DOWN: 'border-red-500/35 hover:border-red-400/60',
  TIMEOUT: 'border-orange-500/35 hover:border-orange-400/60',
  PENDING: 'border-border-subtle hover:border-white/20',
  PAUSED: 'border-border-subtle hover:border-white/20 opacity-85',
};

const LATENCY_COLOR_BY_STATUS: Readonly<Record<MonitorDisplayStatus, string>> = {
  UP: 'text-text-primary',
  DOWN: 'text-red-400',
  TIMEOUT: 'text-orange-400',
  PENDING: 'text-text-secondary',
  PAUSED: 'text-text-muted',
};

@Component({
  selector: 'app-monitor-card',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, StatusBadgeComponent, LatencyPipe, RelativeTimePipe],
  template: `
    <article
      class="group relative flex flex-col justify-between rounded-xl border bg-surface p-5 transition duration-150"
      [class]="cardBorderClass()"
    >
      <a
        [routerLink]="['/monitors', monitor().id]"
        class="absolute inset-0 z-0 rounded-xl focus:ring-2 focus:ring-accent/60 focus:outline-none"
        [attr.aria-label]="'Ver detalle de ' + monitor().name"
      ></a>

      <div class="flex items-start justify-between gap-3">
        <div class="min-w-0">
          <h3
            class="truncate text-base font-semibold text-white transition group-hover:text-accent"
          >
            {{ monitor().name }}
          </h3>
          <p class="mt-1 truncate font-mono text-xs text-text-secondary" [title]="monitor().url">
            {{ monitor().url }}
          </p>
        </div>

        <app-status-badge class="shrink-0" [status]="displayStatus()" />
      </div>

      <div class="mt-6 flex items-end justify-between gap-3 border-t border-border-subtle pt-4">
        <div class="flex items-center gap-6">
          <div>
            <p class="text-[11px] text-text-muted">Latencia</p>
            <p class="mt-0.5 font-mono text-sm font-semibold" [class]="latencyColorClass()">
              {{ monitor().active ? (monitor().lastLatencyMs | latency) : '—' }}
            </p>
          </div>

          <div>
            <p class="text-[11px] text-text-muted">Último check</p>
            <p class="mt-0.5 text-xs text-text-secondary">
              @if (monitor().active) {
                {{ monitor().lastCheckedAt | relativeTime }}
              } @else {
                Pausado
              }
            </p>
          </div>
        </div>

        <div class="relative z-10 flex items-center gap-1">
          <button
            type="button"
            class="flex h-8 w-8 items-center justify-center rounded-lg border transition disabled:cursor-not-allowed disabled:opacity-40"
            [class]="
              monitor().active
                ? 'border-transparent text-text-secondary hover:bg-white/5 hover:text-white'
                : 'border-accent/40 bg-accent/15 text-accent hover:bg-accent/25'
            "
            [disabled]="busy()"
            [attr.aria-label]="monitor().active ? 'Pausar monitor' : 'Reanudar monitor'"
            [title]="monitor().active ? 'Pausar' : 'Reanudar'"
            (click)="toggleRequested.emit(monitor())"
          >
            @if (monitor().active) {
              <svg
                class="h-4 w-4"
                viewBox="0 0 24 24"
                fill="none"
                stroke="currentColor"
                stroke-width="1.8"
              >
                <circle cx="12" cy="12" r="9" />
                <path stroke-linecap="round" d="M10 9v6M14 9v6" />
              </svg>
            } @else {
              <svg class="h-4 w-4" viewBox="0 0 24 24" fill="currentColor">
                <path
                  d="M8.5 6.8v10.4a.6.6 0 00.9.5l8.2-5.2a.6.6 0 000-1L9.4 6.3a.6.6 0 00-.9.5z"
                />
              </svg>
            }
          </button>

          <button
            type="button"
            class="flex h-8 w-8 items-center justify-center rounded-lg text-text-secondary transition hover:bg-white/5 hover:text-white disabled:cursor-not-allowed disabled:opacity-40"
            [disabled]="busy()"
            aria-label="Editar monitor"
            title="Editar"
            (click)="editRequested.emit(monitor())"
          >
            <svg
              class="h-4 w-4"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              stroke-width="1.8"
            >
              <path
                stroke-linecap="round"
                stroke-linejoin="round"
                d="M16.5 3.5a2.1 2.1 0 013 3L7 19l-4 1 1-4L16.5 3.5z"
              />
            </svg>
          </button>

          <button
            type="button"
            class="flex h-8 w-8 items-center justify-center rounded-lg text-text-secondary transition hover:bg-red-500/10 hover:text-red-400 disabled:cursor-not-allowed disabled:opacity-40"
            [disabled]="busy()"
            aria-label="Eliminar monitor"
            title="Eliminar"
            (click)="deleteRequested.emit(monitor())"
          >
            <svg
              class="h-4 w-4"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              stroke-width="1.8"
            >
              <path
                stroke-linecap="round"
                stroke-linejoin="round"
                d="M4 7h16M10 11v6M14 11v6M6 7l1 12a2 2 0 002 2h6a2 2 0 002-2l1-12M9 7V4a1 1 0 011-1h4a1 1 0 011 1v3"
              />
            </svg>
          </button>
        </div>
      </div>
    </article>
  `,
})
export class MonitorCardComponent {
  readonly monitor = input.required<Monitor>();
  readonly busy = input(false);

  readonly toggleRequested = output<Monitor>();
  readonly editRequested = output<Monitor>();
  readonly deleteRequested = output<Monitor>();

  protected readonly displayStatus = computed(() => resolveDisplayStatus(this.monitor()));
  protected readonly cardBorderClass = computed(() => CARD_BORDER_BY_STATUS[this.displayStatus()]);
  protected readonly latencyColorClass = computed(
    () => LATENCY_COLOR_BY_STATUS[this.displayStatus()],
  );
}
