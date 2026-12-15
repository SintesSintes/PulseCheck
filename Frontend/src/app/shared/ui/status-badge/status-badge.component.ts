import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { type MonitorDisplayStatus } from '@core/models/monitor.model';
import { MONITOR_STATUS_META } from '@core/utils/monitor-status.util';

@Component({
  selector: 'app-status-badge',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <span
      class="inline-flex items-center gap-1.5 rounded-full border px-2.5 py-0.5 text-xs font-medium tracking-wide"
      [class]="meta().badgeClasses"
    >
      <span class="h-1.5 w-1.5 rounded-full" [class]="meta().dotClasses" aria-hidden="true"></span>
      {{ meta().label }}
    </span>
  `,
})
export class StatusBadgeComponent {
  readonly status = input.required<MonitorDisplayStatus>();

  protected readonly meta = computed(() => MONITOR_STATUS_META[this.status()]);
}
