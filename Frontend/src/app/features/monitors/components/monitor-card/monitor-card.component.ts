import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { type Monitor } from '@core/models/monitor.model';
import { resolveDisplayStatus } from '@core/utils/monitor-status.util';
import { LatencyPipe } from '@shared/pipes/latency.pipe';
import { RelativeTimePipe } from '@shared/pipes/relative-time.pipe';
import { StatusBadgeComponent } from '@shared/ui/status-badge/status-badge.component';

@Component({
  selector: 'app-monitor-card',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [StatusBadgeComponent, LatencyPipe, RelativeTimePipe],
  template: `
    <article class="rounded-xl border border-border-subtle bg-surface p-5">
      <div class="flex items-start justify-between gap-3">
        <div class="min-w-0">
          <h3 class="truncate text-base font-semibold text-text-primary">{{ monitor().name }}</h3>
          <p class="mt-0.5 truncate font-mono text-xs text-text-secondary">{{ monitor().url }}</p>
        </div>
        <app-status-badge [status]="displayStatus()" />
      </div>
      <div class="mt-4 flex items-center justify-between text-xs text-text-secondary">
        <span>Latencia: {{ monitor().lastLatencyMs | latency }}</span>
        <span>{{ monitor().lastCheckedAt | relativeTime }}</span>
      </div>
    </article>
  `,
})
export class MonitorCardComponent {
  readonly monitor = input.required<Monitor>();
  protected readonly displayStatus = computed(() => resolveDisplayStatus(this.monitor()));
}
