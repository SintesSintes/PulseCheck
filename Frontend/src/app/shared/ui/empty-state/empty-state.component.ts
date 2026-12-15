import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';

@Component({
  selector: 'app-empty-state',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section
      class="flex flex-col items-center justify-center rounded-2xl border border-dashed border-border-default bg-surface/60 px-6 py-14 text-center"
    >
      <div
        class="mb-4 flex h-12 w-12 items-center justify-center rounded-xl border border-border-subtle bg-surface-elevated text-accent"
        aria-hidden="true"
      >
        <svg
          class="h-6 w-6"
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          stroke-width="1.8"
        >
          <path stroke-linecap="round" stroke-linejoin="round" d="M3 12h4l3-7 4 14 3-7h4" />
        </svg>
      </div>
      <h2 class="text-lg font-semibold text-text-primary">{{ title() }}</h2>
      <p class="mt-1.5 max-w-md text-sm text-text-secondary">{{ description() }}</p>
      @if (actionLabel()) {
        <button
          type="button"
          class="mt-6 inline-flex items-center gap-2 rounded-lg bg-accent px-4 py-2.5 text-sm font-medium text-white transition hover:bg-accent-hover focus:outline-none focus:ring-2 focus:ring-accent/50"
          (click)="action.emit()"
        >
          {{ actionLabel() }}
        </button>
      }
    </section>
  `,
})
export class EmptyStateComponent {
  readonly title = input.required<string>();
  readonly description = input.required<string>();
  readonly actionLabel = input<string | null>(null);
  readonly action = output<void>();
}
