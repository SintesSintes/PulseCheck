import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AuthService } from '@core/services/auth.service';
import { applyServerFieldErrors, normalizeHttpError } from '@core/utils/api-error.util';
import { finalize } from 'rxjs';
import { AuthCardShellComponent } from '../../components/auth-card-shell.component';

@Component({
  selector: 'app-forgot-password-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [ReactiveFormsModule, RouterLink, AuthCardShellComponent],
  template: `
    <app-auth-card-shell
      title="Recuperar contraseña"
      subtitle="Te enviaremos un enlace para restablecer tu acceso"
    >
      @if (formError(); as errorMessage) {
        <div
          class="mb-5 rounded-lg border border-red-500/40 bg-red-500/10 px-3.5 py-2.5 text-sm text-red-300"
          role="alert"
        >
          {{ errorMessage }}
        </div>
      }

      @if (successMessage(); as message) {
        <div
          class="rounded-xl border border-emerald-500/30 bg-emerald-500/10 p-4 text-sm text-emerald-200"
          role="status"
        >
          <p class="font-medium text-emerald-300">Solicitud enviada</p>
          <p class="mt-1 leading-relaxed">{{ message }}</p>
          <a
            routerLink="/auth/login"
            class="mt-4 inline-block text-xs font-medium text-accent hover:text-blue-300"
          >
            ← Volver a iniciar sesión
          </a>
        </div>
      } @else {
        <form class="space-y-4" [formGroup]="form" (ngSubmit)="onSubmit()" novalidate>
          <div>
            <label for="forgot-email" class="block text-xs font-medium text-slate-200">
              Correo electrónico
            </label>
            <input
              id="forgot-email"
              type="email"
              autocomplete="email"
              formControlName="email"
              placeholder="nombre@empresa.com"
              class="mt-1.5 w-full rounded-lg border border-white/10 bg-input-bg px-3.5 py-2.5 text-sm text-white placeholder-slate-500 transition focus:border-accent focus:ring-2 focus:ring-accent/25 focus:outline-none"
              [class.border-red-500]="hasEmailError()"
              [attr.aria-invalid]="hasEmailError()"
            />
            @if (emailError(); as err) {
              <p class="mt-1 text-xs text-red-400">{{ err }}</p>
            }
          </div>

          <button
            type="submit"
            class="flex w-full items-center justify-center rounded-lg bg-accent px-4 py-2.5 text-sm font-medium text-white shadow-lg shadow-blue-500/20 transition hover:bg-accent-hover focus:ring-2 focus:ring-accent/50 focus:outline-none disabled:cursor-not-allowed disabled:opacity-60"
            [disabled]="submitting()"
          >
            {{ submitting() ? 'Enviando...' : 'Enviar enlace de recuperación' }}
          </button>
        </form>
      }

      <p auth-footer>
        ¿Recordaste tu contraseña?
        <a routerLink="/auth/login" class="font-medium text-accent transition hover:text-blue-300">
          Inicia sesión
        </a>
      </p>
    </app-auth-card-shell>
  `,
})
export class ForgotPasswordPageComponent {
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly authService = inject(AuthService);

  protected readonly submitting = signal(false);
  protected readonly formError = signal<string | null>(null);
  protected readonly successMessage = signal<string | null>(null);

  protected readonly form = this.fb.group({
    email: ['', [Validators.required, Validators.email]],
  });

  protected hasEmailError(): boolean {
    const control = this.form.controls.email;
    return control.invalid && (control.touched || control.dirty);
  }

  protected emailError(): string | null {
    const control = this.form.controls.email;
    if (!this.hasEmailError()) return null;
    if (control.hasError('serverError')) return String(control.getError('serverError'));
    if (control.hasError('required')) return 'El correo electrónico es obligatorio.';
    if (control.hasError('email')) return 'Ingresá un correo electrónico válido.';
    return null;
  }

  protected onSubmit(): void {
    if (this.submitting()) {
      return;
    }

    this.formError.set(null);
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }

    const { email } = this.form.getRawValue();
    this.submitting.set(true);

    this.authService
      .forgotPassword({ email: email.trim() })
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({
        next: (response) => {
          this.successMessage.set(response.message);
        },
        error: (err: unknown) => {
          const apiError = normalizeHttpError(err);
          this.formError.set(apiError.message);
          applyServerFieldErrors(this.form, apiError.fieldErrors);
        },
      });
  }
}
