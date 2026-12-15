import { ChangeDetectionStrategy, Component, output } from '@angular/core';
import { ModalShellComponent } from '@shared/ui/modal-shell/modal-shell.component';

@Component({
  selector: 'app-monitor-form-modal',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [ModalShellComponent],
  template: `
    <app-modal-shell title="Monitor" (closed)="closed.emit()">
      <p class="text-sm text-text-secondary">Formulario de monitor (HU-08).</p>
    </app-modal-shell>
  `,
})
export class MonitorFormModalComponent {
  readonly closed = output<void>();
}
