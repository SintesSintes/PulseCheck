import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { type MonitorsSummary } from '../../state/monitors.store';

@Component({
  selector: 'app-monitor-summary-bar',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="grid grid-cols-2 gap-3 sm:grid-cols-4">
      <div class="rounded-xl border border-border-subtle bg-surface p-4">
        <p class="text-xs text-text-secondary">Total</p>
        <p class="mt-1 text-2xl font-semibold text-text-primary">{{ summary().total }}</p>
      </div>
      <div class="rounded-xl border border-border-subtle bg-surface p-4">
        <p class="text-xs text-emerald-400">UP</p>
        <p class="mt-1 text-2xl font-semibold text-text-primary">{{ summary().up }}</p>
      </div>
      <div class="rounded-xl border border-border-subtle bg-surface p-4">
        <p class="text-xs text-red-400">DOWN</p>
        <p class="mt-1 text-2xl font-semibold text-text-primary">{{ summary().down }}</p>
      </div>
      <div class="rounded-xl border border-border-subtle bg-surface p-4">
        <p class="text-xs text-slate-400">Pausados / Otros</p>
        <p class="mt-1 text-2xl font-semibold text-text-primary">
          {{ summary().paused + summary().timeout + summary().pending }}
        </p>
      </div>
    </section>
  `,
})
export class MonitorSummaryBarComponent {
  readonly summary = input.required<MonitorsSummary>();
}
