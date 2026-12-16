import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { type MonitorStatusFilter } from '../../state/monitors.store';

interface FilterOption {
  readonly value: MonitorStatusFilter;
  readonly label: string;
}

const FILTER_OPTIONS: readonly FilterOption[] = [
  { value: 'ALL', label: 'Todos' },
  { value: 'UP', label: 'UP' },
  { value: 'DOWN', label: 'DOWN' },
  { value: 'TIMEOUT', label: 'TIMEOUT' },
  { value: 'PAUSED', label: 'Pausados' },
];

@Component({
  selector: 'app-monitor-filter-bar',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div
      class="flex flex-col gap-3 rounded-xl border border-border-subtle bg-surface/80 p-3 sm:flex-row sm:items-center sm:justify-between"
    >
      <div class="relative flex-1 sm:max-w-sm">
        <svg
          class="pointer-events-none absolute top-1/2 left-3 h-4 w-4 -translate-y-1/2 text-text-muted"
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          stroke-width="2"
          aria-hidden="true"
        >
          <circle cx="11" cy="11" r="7" />
          <path stroke-linecap="round" d="M20 20l-3.5-3.5" />
        </svg>
        <input
          type="search"
          [value]="searchQuery()"
          (input)="onSearchInput($event)"
          placeholder="Buscar por nombre o URL..."
          aria-label="Buscar monitores por nombre o URL"
          class="w-full rounded-lg border border-border-subtle bg-input-bg py-2 pr-3 pl-9 text-sm text-text-primary placeholder-text-muted transition focus:border-accent focus:ring-2 focus:ring-accent/25 focus:outline-none"
        />
      </div>

      <div class="flex flex-wrap items-center gap-1.5" role="group" aria-label="Filtrar por estado">
        @for (option of filterOptions; track option.value) {
          <button
            type="button"
            class="rounded-lg border px-3 py-1.5 text-xs font-medium transition"
            [class]="
              activeFilter() === option.value
                ? 'border-accent/40 bg-accent/20 text-blue-300'
                : 'border-border-subtle bg-surface-elevated/60 text-text-secondary hover:border-white/20 hover:text-text-primary'
            "
            (click)="filterChange.emit(option.value)"
          >
            {{ option.label }}
          </button>
        }
      </div>
    </div>
  `,
})
export class MonitorFilterBarComponent {
  readonly searchQuery = input.required<string>();
  readonly activeFilter = input.required<MonitorStatusFilter>();

  readonly searchChange = output<string>();
  readonly filterChange = output<MonitorStatusFilter>();

  protected readonly filterOptions = FILTER_OPTIONS;

  protected onSearchInput(event: Event): void {
    const target = event.target as HTMLInputElement;
    this.searchChange.emit(target.value);
  }
}
