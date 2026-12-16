import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { type CheckResult } from '@core/models/history.model';
import { LatencyPipe } from '@shared/pipes/latency.pipe';
import { RelativeTimePipe } from '@shared/pipes/relative-time.pipe';
import { StatusBadgeComponent } from '@shared/ui/status-badge/status-badge.component';

@Component({
  selector: 'app-check-history-table',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe, StatusBadgeComponent, LatencyPipe, RelativeTimePipe],
  template: `
    <section class="overflow-hidden rounded-xl border border-border-subtle bg-surface">
      <header class="border-b border-border-subtle px-5 py-4">
        <h2 class="text-base font-semibold text-white">Últimos eventos</h2>
        <p class="text-xs text-text-secondary">Detalle cronológico de comprobaciones recientes</p>
      </header>

      @if (checks().length === 0) {
        <p class="px-5 py-10 text-center text-sm text-text-secondary">
          Todavía no existen chequeos registrados para este monitor.
        </p>
      } @else {
        <div class="overflow-x-auto">
          <table class="w-full text-left text-sm">
            <thead
              class="border-b border-border-subtle bg-surface-elevated/50 text-xs text-text-secondary uppercase"
            >
              <tr>
                <th class="px-5 py-3 font-medium">Estado</th>
                <th class="px-5 py-3 font-medium">HTTP</th>
                <th class="px-5 py-3 font-medium">Latencia</th>
                <th class="px-5 py-3 font-medium">Fecha</th>
                <th class="px-5 py-3 font-medium">Observación</th>
              </tr>
            </thead>
            <tbody class="divide-y divide-border-subtle">
              @for (check of checks(); track check.id) {
                <tr class="transition hover:bg-white/[0.02]">
                  <td class="px-5 py-3.5">
                    <app-status-badge [status]="check.status" />
                  </td>
                  <td class="px-5 py-3.5 font-mono text-xs text-text-primary">
                    {{ check.httpStatusCode ?? '—' }}
                  </td>
                  <td class="px-5 py-3.5 font-mono text-xs text-text-primary">
                    {{ check.latencyMs | latency }}
                  </td>
                  <td class="px-5 py-3.5 text-xs text-text-secondary">
                    <div>{{ check.checkedAt | date: 'dd/MM/yyyy HH:mm:ss' }}</div>
                    <div class="text-[11px] text-text-muted">
                      {{ check.checkedAt | relativeTime }}
                    </div>
                  </td>
                  <td
                    class="max-w-xs truncate px-5 py-3.5 text-xs text-text-secondary"
                    [title]="check.errorMessage ?? 'OK'"
                  >
                    {{ check.errorMessage ?? 'Respuesta esperada' }}
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      }
    </section>
  `,
})
export class CheckHistoryTableComponent {
  readonly checks = input<readonly CheckResult[]>([]);
}
