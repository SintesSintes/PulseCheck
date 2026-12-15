import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { ModalShellComponent } from '../modal-shell/modal-shell.component';

@Component({
  selector: 'app-confirm-dialog',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [ModalShellComponent],
  template: `
    <app-modal-shell [title]="title()" [closeOnBackdrop]="!busy()" (closed)="cancelled.emit()">
      <p class="text-sm leading-relaxed text-text-secondary">{{ message() }}</p>

      <div class="mt-6 flex items-center justify-end gap-3">
        <button
          type="button"
          class="rounded-lg border border-border-default px-4 py-2 text-sm font-medium text-text-secondary transition hover:bg-white/5 hover:text-text-primary disabled:opacity-50"
          [disabled]="busy()"
          (click)="cancelled.emit()"
        >
          {{ cancelLabel() }}
        </button>
        <button
          type="button"
          class="rounded-lg bg-red-600 px-4 py-2 text-sm font-medium text-white transition hover:bg-red-500 disabled:cursor-not-allowed disabled:opacity-50"
          [disabled]="busy()"
          (click)="confirmed.emit()"
        >
          {{ busy() ? 'Procesando...' : confirmLabel() }}
        </button>
      </div>
    </app-modal-shell>
  `,
})
export class ConfirmDialogComponent {
  readonly title = input.required<string>();
  readonly message = input.required<string>();
  readonly confirmLabel = input('Confirmar');
  readonly cancelLabel = input('Cancelar');
  readonly busy = input(false);

  readonly confirmed = output<void>();
  readonly cancelled = output<void>();
}
