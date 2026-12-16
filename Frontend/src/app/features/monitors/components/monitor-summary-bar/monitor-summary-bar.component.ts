import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { type MonitorsSummary } from '../../state/monitors.store';

@Component({
  selector: 'app-monitor-summary-bar',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section
      class="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4"
      aria-label="Resumen de monitores"
    >
      <article class="rounded-xl border border-border-subtle bg-surface p-5">
        <div class="flex items-center justify-between text-xs font-medium text-text-secondary">
          <span>Total de Monitores</span>
          <svg
            class="h-4 w-4 text-text-muted"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            stroke-width="1.8"
            aria-hidden="true"
          >
            <rect x="3" y="4" width="18" height="7" rx="2" />
            <rect x="3" y="13" width="18" height="7" rx="2" />
          </svg>
        </div>
        <div class="mt-3 flex items-baseline gap-2.5">
          <span class="text-3xl font-semibold tracking-tight text-white">{{
            summary().total
          }}</span>
          <span class="text-xs text-text-secondary"
            >{{ summary().activeCount }} activos en red</span
          >
        </div>
      </article>

      <article class="rounded-xl border border-border-subtle bg-surface p-5">
        <div class="flex items-center justify-between text-xs font-medium text-text-secondary">
          <span>Operativos (UP)</span>
          <span class="h-2 w-2 rounded-full bg-emerald-400" aria-hidden="true"></span>
        </div>
        <div class="mt-3 flex items-baseline gap-2.5">
          <span class="text-3xl font-semibold tracking-tight text-emerald-400">{{
            summary().up
          }}</span>
          <span class="font-mono text-xs text-emerald-400/90">{{ summary().upPercentage }}</span>
        </div>
      </article>

      <article class="rounded-xl border border-border-subtle bg-surface p-5">
        <div class="flex items-center justify-between text-xs font-medium text-text-secondary">
          <span>Caídos / Timeout</span>
          <span class="h-2 w-2 rounded-full bg-red-400" aria-hidden="true"></span>
        </div>
        <div class="mt-3 flex items-baseline gap-2.5">
          <span class="text-3xl font-semibold tracking-tight text-red-400">
            {{ summary().downOrTimeout }}
          </span>
          <span class="font-mono text-[11px] text-orange-300/90">
            {{ summary().down }} DOWN · {{ summary().timeout }} TIMEOUT
          </span>
        </div>
      </article>

      <article class="rounded-xl border border-border-subtle bg-surface p-5">
        <div class="flex items-center justify-between text-xs font-medium text-text-secondary">
          <span>Pausados</span>
          <span class="h-2 w-2 rounded-full bg-slate-500" aria-hidden="true"></span>
        </div>
        <div class="mt-3 flex items-baseline gap-2.5">
          <span class="text-3xl font-semibold tracking-tight text-slate-300">
            {{ summary().paused }}
          </span>
          <span class="text-xs text-text-muted">sin alertas</span>
        </div>
      </article>
    </section>
  `,
})
export class MonitorSummaryBarComponent {
  readonly summary = input.required<MonitorsSummary>();
}
