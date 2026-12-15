import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { type CheckResult } from '@core/models/history.model';

@Component({
  selector: 'app-latency-chart',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div
      class="flex h-64 items-center justify-center rounded-xl border border-border-subtle bg-surface p-4 text-sm text-text-secondary"
    >
      Gráfico Apache ECharts ({{ points().length }} puntos) — HU-08
    </div>
  `,
})
export class LatencyChartComponent {
  readonly points = input<readonly CheckResult[]>([]);
}
