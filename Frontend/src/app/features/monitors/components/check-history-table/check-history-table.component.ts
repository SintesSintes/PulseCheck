import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { type CheckResult } from '@core/models/history.model';

@Component({
  selector: 'app-check-history-table',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="rounded-xl border border-border-subtle bg-surface p-4 text-sm text-text-secondary">
      Tabla de historial ({{ checks().length }} eventos) — HU-08
    </div>
  `,
})
export class CheckHistoryTableComponent {
  readonly checks = input<readonly CheckResult[]>([]);
}
