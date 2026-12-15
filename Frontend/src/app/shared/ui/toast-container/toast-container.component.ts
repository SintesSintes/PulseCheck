import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { ToastService, type ToastVariant } from '@core/services/toast.service';

const VARIANT_CLASSES: Readonly<Record<ToastVariant, string>> = {
  success: 'border-emerald-500/40 bg-emerald-950/90 text-emerald-100',
  error: 'border-red-500/40 bg-red-950/90 text-red-100',
  info: 'border-accent/40 bg-surface-elevated/95 text-text-primary',
};

@Component({
  selector: 'app-toast-container',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div
      class="pointer-events-none fixed right-4 bottom-4 z-50 flex w-full max-w-sm flex-col gap-2.5"
      aria-live="polite"
      aria-atomic="true"
    >
      @for (toast of toastService.toasts(); track toast.id) {
        <div
          class="pointer-events-auto flex items-start justify-between gap-3 rounded-xl border px-4 py-3 text-sm shadow-xl backdrop-blur-md"
          [class]="variantClass(toast.variant)"
          role="status"
        >
          <span class="leading-snug">{{ toast.message }}</span>
          <button
            type="button"
            class="shrink-0 rounded p-0.5 text-current/70 transition hover:text-current"
            aria-label="Cerrar notificación"
            (click)="toastService.dismiss(toast.id)"
          >
            <svg
              class="h-4 w-4"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              stroke-width="2"
            >
              <path stroke-linecap="round" stroke-linejoin="round" d="M6 18L18 6M6 6l12 12" />
            </svg>
          </button>
        </div>
      }
    </div>
  `,
})
export class ToastContainerComponent {
  protected readonly toastService = inject(ToastService);

  protected variantClass(variant: ToastVariant): string {
    return VARIANT_CLASSES[variant];
  }
}
