import {
  ChangeDetectionStrategy,
  Component,
  computed,
  effect,
  inject,
  input,
  output,
} from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { type NormalizedApiError } from '@core/models/api-error.model';
import { type CreateMonitorRequest, type Monitor } from '@core/models/monitor.model';
import { applyServerFieldErrors } from '@core/utils/api-error.util';
import { httpUrlValidator, timingsCrossValidator } from '@core/utils/monitor.validators';
import { ModalShellComponent } from '@shared/ui/modal-shell/modal-shell.component';

@Component({
  selector: 'app-monitor-form-modal',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [ReactiveFormsModule, ModalShellComponent],
  template: `
    <app-modal-shell
      [title]="modalTitle()"
      [subtitle]="modalSubtitle()"
      [closeOnBackdrop]="!submitting()"
      (closed)="onCancel()"
    >
      @if (apiError(); as err) {
        <div
          class="mb-4 rounded-lg border border-red-500/40 bg-red-500/10 px-3.5 py-2.5 text-sm text-red-300"
          role="alert"
        >
          {{ err.message }}
        </div>
      }

      <form class="space-y-4" [formGroup]="form" (ngSubmit)="onSubmit()" novalidate>
        <div>
          <label for="monitor-name" class="block text-xs font-medium text-slate-200">
            Nombre del monitor
          </label>
          <input
            id="monitor-name"
            type="text"
            formControlName="name"
            placeholder="Ej. API Pagos Producción"
            class="mt-1.5 w-full rounded-lg border border-white/10 bg-input-bg px-3.5 py-2.5 text-sm text-white placeholder-slate-500 transition focus:border-accent focus:ring-2 focus:ring-accent/25 focus:outline-none"
            [class.border-red-500]="hasFieldError('name')"
          />
          @if (nameError(); as msg) {
            <p class="mt-1 text-xs text-red-400">{{ msg }}</p>
          }
        </div>

        <div>
          <label for="monitor-url" class="block text-xs font-medium text-slate-200">
            URL del endpoint
          </label>
          <input
            id="monitor-url"
            type="url"
            formControlName="url"
            placeholder="https://api.ejemplo.com/health"
            class="mt-1.5 w-full rounded-lg border border-white/10 bg-input-bg px-3.5 py-2.5 font-mono text-sm text-white placeholder-slate-500 transition focus:border-accent focus:ring-2 focus:ring-accent/25 focus:outline-none"
            [class.border-red-500]="hasFieldError('url')"
          />
          @if (urlError(); as msg) {
            <p class="mt-1 text-xs text-red-400">{{ msg }}</p>
          }
        </div>

        <div class="grid grid-cols-1 gap-4 sm:grid-cols-3">
          <div>
            <label for="monitor-interval" class="block text-xs font-medium text-slate-200">
              Intervalo (seg)
            </label>
            <input
              id="monitor-interval"
              type="number"
              min="10"
              max="3600"
              formControlName="intervalSeconds"
              class="mt-1.5 w-full rounded-lg border border-white/10 bg-input-bg px-3 py-2.5 font-mono text-sm text-white transition focus:border-accent focus:ring-2 focus:ring-accent/25 focus:outline-none"
              [class.border-red-500]="hasFieldError('intervalSeconds')"
            />
            @if (intervalError(); as msg) {
              <p class="mt-1 text-xs text-red-400">{{ msg }}</p>
            }
          </div>

          <div>
            <label for="monitor-timeout" class="block text-xs font-medium text-slate-200">
              Timeout (ms)
            </label>
            <input
              id="monitor-timeout"
              type="number"
              min="500"
              max="30000"
              step="100"
              formControlName="timeoutMs"
              class="mt-1.5 w-full rounded-lg border border-white/10 bg-input-bg px-3 py-2.5 font-mono text-sm text-white transition focus:border-accent focus:ring-2 focus:ring-accent/25 focus:outline-none"
              [class.border-red-500]="hasFieldError('timeoutMs') || hasCrossTimingError()"
            />
            @if (timeoutError(); as msg) {
              <p class="mt-1 text-xs text-red-400">{{ msg }}</p>
            }
          </div>

          <div>
            <label for="monitor-status-code" class="block text-xs font-medium text-slate-200">
              HTTP esperado
            </label>
            <input
              id="monitor-status-code"
              type="number"
              min="100"
              max="599"
              formControlName="expectedStatusCode"
              class="mt-1.5 w-full rounded-lg border border-white/10 bg-input-bg px-3 py-2.5 font-mono text-sm text-white transition focus:border-accent focus:ring-2 focus:ring-accent/25 focus:outline-none"
              [class.border-red-500]="hasFieldError('expectedStatusCode')"
            />
            @if (statusCodeError(); as msg) {
              <p class="mt-1 text-xs text-red-400">{{ msg }}</p>
            }
          </div>
        </div>

        @if (hasCrossTimingError()) {
          <p class="text-xs text-red-400">
            El timeout en ms debe ser menor al intervalo de chequeo (intervalo × 1000 ms).
          </p>
        }

        <div class="flex items-center justify-end gap-3 border-t border-border-subtle pt-4">
          <button
            type="button"
            class="rounded-lg border border-border-default px-4 py-2 text-sm font-medium text-text-secondary transition hover:bg-white/5 hover:text-text-primary disabled:opacity-50"
            [disabled]="submitting()"
            (click)="onCancel()"
          >
            Cancelar
          </button>
          <button
            type="submit"
            class="rounded-lg bg-accent px-4 py-2 text-sm font-semibold text-white transition hover:bg-accent-hover focus:ring-2 focus:ring-accent/50 focus:outline-none disabled:cursor-not-allowed disabled:opacity-60"
            [disabled]="submitting()"
          >
            {{ submitting() ? 'Guardando...' : submitLabel() }}
          </button>
        </div>
      </form>
    </app-modal-shell>
  `,
})
export class MonitorFormModalComponent {
  private readonly fb = inject(NonNullableFormBuilder);

  readonly monitor = input<Monitor | null>(null);
  readonly submitting = input(false);
  readonly apiError = input<NormalizedApiError | null>(null);

  readonly submitted = output<CreateMonitorRequest>();
  readonly closed = output<void>();

  protected readonly isEditing = computed(() => this.monitor() !== null);
  protected readonly modalTitle = computed(() =>
    this.isEditing() ? 'Editar monitor' : 'Nuevo monitor',
  );
  protected readonly modalSubtitle = computed(() =>
    this.isEditing()
      ? 'Actualizá los parámetros de chequeo del endpoint.'
      : 'Registrá un endpoint HTTP/HTTPS para monitorearlo en tiempo real.',
  );
  protected readonly submitLabel = computed(() =>
    this.isEditing() ? 'Guardar cambios' : 'Guardar monitor',
  );

  protected readonly form = this.fb.group(
    {
      name: ['', [Validators.required, Validators.minLength(2), Validators.maxLength(100)]],
      url: ['', [Validators.required, Validators.maxLength(2048), httpUrlValidator()]],
      intervalSeconds: [60, [Validators.required, Validators.min(10), Validators.max(3600)]],
      timeoutMs: [5000, [Validators.required, Validators.min(500), Validators.max(30000)]],
      expectedStatusCode: [200, [Validators.required, Validators.min(100), Validators.max(599)]],
    },
    { validators: [timingsCrossValidator('intervalSeconds', 'timeoutMs')] },
  );

  constructor() {
    effect(() => {
      const current = this.monitor();
      if (current) {
        this.form.reset({
          name: current.name,
          url: current.url,
          intervalSeconds: current.intervalSeconds,
          timeoutMs: current.timeoutMs,
          expectedStatusCode: current.expectedStatusCode,
        });
      } else {
        this.form.reset({
          name: '',
          url: '',
          intervalSeconds: 60,
          timeoutMs: 5000,
          expectedStatusCode: 200,
        });
      }
    });

    effect(() => {
      const err = this.apiError();
      if (err) {
        applyServerFieldErrors(this.form, err.fieldErrors);
      }
    });
  }

  protected hasFieldError(
    controlName: 'name' | 'url' | 'intervalSeconds' | 'timeoutMs' | 'expectedStatusCode',
  ): boolean {
    const control = this.form.controls[controlName];
    return control.invalid && (control.touched || control.dirty);
  }

  protected hasCrossTimingError(): boolean {
    return (
      this.form.hasError('timeoutExceedsInterval') &&
      (this.form.controls.timeoutMs.touched ||
        this.form.controls.timeoutMs.dirty ||
        this.form.controls.intervalSeconds.touched ||
        this.form.controls.intervalSeconds.dirty)
    );
  }

  protected nameError(): string | null {
    const control = this.form.controls.name;
    if (!this.hasFieldError('name')) return null;
    if (control.hasError('serverError')) return String(control.getError('serverError'));
    if (control.hasError('required')) return 'El nombre es obligatorio.';
    if (control.hasError('minlength') || control.hasError('maxlength')) {
      return 'Debe tener entre 2 y 100 caracteres.';
    }
    return null;
  }

  protected urlError(): string | null {
    const control = this.form.controls.url;
    if (!this.hasFieldError('url')) return null;
    if (control.hasError('serverError')) return String(control.getError('serverError'));
    if (control.hasError('required')) return 'La URL es obligatoria.';
    if (control.hasError('invalidUrlProtocol'))
      return 'La URL debe comenzar con http:// o https://.';
    if (control.hasError('urlMaxLength')) return 'La URL no puede superar los 2048 caracteres.';
    if (control.hasError('invalidUrl'))
      return 'Ingresá una URL válida (ej. https://api.dominio.com).';
    return null;
  }

  protected intervalError(): string | null {
    const control = this.form.controls.intervalSeconds;
    if (!this.hasFieldError('intervalSeconds')) return null;
    if (control.hasError('serverError')) return String(control.getError('serverError'));
    if (control.hasError('required')) return 'El intervalo es obligatorio.';
    if (control.hasError('min') || control.hasError('max')) return 'Debe ser entre 10 y 3600 s.';
    return null;
  }

  protected timeoutError(): string | null {
    const control = this.form.controls.timeoutMs;
    if (!this.hasFieldError('timeoutMs')) return null;
    if (control.hasError('serverError')) return String(control.getError('serverError'));
    if (control.hasError('required')) return 'El timeout es obligatorio.';
    if (control.hasError('min') || control.hasError('max')) return 'Debe ser entre 500 y 30000 ms.';
    return null;
  }

  protected statusCodeError(): string | null {
    const control = this.form.controls.expectedStatusCode;
    if (!this.hasFieldError('expectedStatusCode')) return null;
    if (control.hasError('serverError')) return String(control.getError('serverError'));
    if (control.hasError('required')) return 'Requerido.';
    if (control.hasError('min') || control.hasError('max')) return 'Entre 100 y 599.';
    return null;
  }

  protected onCancel(): void {
    if (!this.submitting()) {
      this.closed.emit();
    }
  }

  protected onSubmit(): void {
    if (this.submitting()) {
      return;
    }

    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const raw = this.form.getRawValue();
    this.submitted.emit({
      name: raw.name.trim(),
      url: raw.url.trim(),
      intervalSeconds: Number(raw.intervalSeconds),
      timeoutMs: Number(raw.timeoutMs),
      expectedStatusCode: Number(raw.expectedStatusCode),
    });
  }
}
