import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';

@Component({
  selector: 'app-modal-shell',
  changeDetection: ChangeDetectionStrategy.OnPush,
  host: {
    '(document:keydown.escape)': 'onEscape()',
  },
  template: `
    <div
      class="fixed inset-0 z-50 flex items-center justify-center p-4"
      role="dialog"
      aria-modal="true"
      [attr.aria-label]="title()"
    >
      <button
        type="button"
        tabindex="-1"
        aria-label="Cerrar modal"
        class="fixed inset-0 bg-black/70 backdrop-blur-xs"
        (click)="onBackdropClick()"
      ></button>

      <div
        class="relative z-10 w-full max-w-lg rounded-2xl border border-border-default bg-surface p-6 shadow-2xl"
      >
        <header class="mb-5 flex items-start justify-between gap-4">
          <div>
            <h2 class="text-lg font-semibold text-text-primary">{{ title() }}</h2>
            @if (subtitle()) {
              <p class="mt-1 text-sm text-text-secondary">{{ subtitle() }}</p>
            }
          </div>
          <button
            type="button"
            class="rounded-lg p-1.5 text-text-secondary transition hover:bg-white/5 hover:text-text-primary focus:outline-none focus:ring-2 focus:ring-accent/50"
            aria-label="Cerrar modal"
            (click)="closed.emit()"
          >
            <svg
              class="h-5 w-5"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              stroke-width="2"
            >
              <path stroke-linecap="round" stroke-linejoin="round" d="M6 18L18 6M6 6l12 12" />
            </svg>
          </button>
        </header>

        <ng-content />
      </div>
    </div>
  `,
})
export class ModalShellComponent {
  readonly title = input.required<string>();
  readonly subtitle = input<string | null>(null);
  readonly closeOnBackdrop = input(true);
  readonly closed = output<void>();

  protected onEscape(): void {
    this.closed.emit();
  }

  protected onBackdropClick(): void {
    if (this.closeOnBackdrop()) {
      this.closed.emit();
    }
  }
}
