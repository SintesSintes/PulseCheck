import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { type SseConnectionState } from '@core/models/sse.model';

interface ConnectionVisual {
  readonly label: string;
  readonly badgeClass: string;
  readonly dotClass: string;
}

const CONNECTION_META: Readonly<Record<SseConnectionState, ConnectionVisual>> = {
  live: {
    label: 'En vivo',
    badgeClass: 'border-emerald-500/30 bg-emerald-500/10 text-emerald-400',
    dotClass: 'bg-emerald-400 animate-pulse',
  },
  connecting: {
    label: 'Conectando...',
    badgeClass: 'border-amber-500/30 bg-amber-500/10 text-amber-300',
    dotClass: 'bg-amber-400 animate-pulse',
  },
  reconnecting: {
    label: 'Reconectando...',
    badgeClass: 'border-amber-500/30 bg-amber-500/10 text-amber-300',
    dotClass: 'bg-amber-400 animate-ping',
  },
  disconnected: {
    label: 'Desconectado',
    badgeClass: 'border-slate-600/40 bg-slate-700/20 text-slate-400',
    dotClass: 'bg-slate-500',
  },
};

@Component({
  selector: 'app-connection-badge',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div
      class="inline-flex items-center gap-2 rounded-full border px-3 py-1 text-xs font-medium"
      [class]="visual().badgeClass"
      role="status"
      aria-live="polite"
    >
      <span class="h-2 w-2 rounded-full" [class]="visual().dotClass" aria-hidden="true"></span>
      <span>{{ visual().label }}</span>
    </div>
  `,
})
export class ConnectionBadgeComponent {
  readonly state = input.required<SseConnectionState>();

  protected readonly visual = computed(() => CONNECTION_META[this.state()]);
}
