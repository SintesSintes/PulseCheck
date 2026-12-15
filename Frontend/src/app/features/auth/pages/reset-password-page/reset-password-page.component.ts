import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AuthService } from '@core/services/auth.service';
import { ToastService } from '@core/services/toast.service';
import { applyServerFieldErrors, normalizeHttpError } from '@core/utils/api-error.util';
import { strongPasswordValidator } from '@core/utils/monitor.validators';
import { finalize } from 'rxjs';
import { AuthCardShellComponent } from '../../components/auth-card-shell.component';

@Component({
  selector: 'app-reset-password-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [ReactiveFormsModule, RouterLink, AuthCardShellComponent],
  template: `
    <app-auth-card-shell
      title="Restablecer contraseña"
      subtitle="Elegí una nueva contraseña segura para tu cuenta"
    >
      @if (formError(); as errorMessage) {
        <div
          class="mb-5 rounded-lg border border-red-500/40 bg-red-500/10 px-3.5 py-2.5 text-sm text-red-300"
          role="alert"
        >
          {{ errorMessage }}
        </div>
      }

      <form class="space-y-4" [formGroup]="form" (ngSubmit)="onSubmit()" novalidate>
        @if (!hasTokenInQuery) {
          <div>
            <label for="reset-token" class="block text-xs font-medium text-slate-200">
              Token de recuperación
            </label>
            <input
              id="reset-token"
              type="text"
              formControlName="token"
              placeholder="Pegá el token recibido"
              class="mt-1.5 w-full rounded-lg border border-white/10 bg-input-bg px-3.5 py-2.5 font-mono text-sm text-white placeholder-slate-500 transition focus:border-accent focus:ring-2 focus:ring-accent/25 focus:outline-none"
            />
          </div>
        }

        <div>
          <label for="reset-new-password" class="block text-xs font-medium text-slate-200">
            Nueva contraseña
          </label>
          <input
            id="reset-new-password"
            type="password"
            autocomplete="new-password"
            formControlName="newPassword"
            placeholder="••••••••"
            class="mt-1.5 w-full rounded-lg border border-white/10 bg-input-bg px-3.5 py-2.5 text-sm text-white placeholder-slate-500 transition focus:border-accent focus:ring-2 focus:ring-accent/25 focus:outline-none"
            [class.border-red-500]="hasPasswordError()"
          />
          <p class="mt-1.5 font-mono text-[11px] text-slate-400">
            Mínimo 8 caracteres, mayúscula, minúscula y número
          </p>
          @if (passwordError(); as err) {
            <p class="mt-1 text-xs text-red-400">{{ err }}</p>
          }
        </div>

        <button
          type="submit"
          class="flex w-full items-center justify-center rounded-lg bg-accent px-4 py-2.5 text-sm font-medium text-white shadow-lg shadow-blue-500/20 transition hover:bg-accent-hover focus:ring-2 focus:ring-accent/50 focus:outline-none disabled:cursor-not-allowed disabled:opacity-60"
          [disabled]="submitting()"
        >
          {{ submitting() ? 'Actualizando...' : 'Guardar nueva contraseña' }}
        </button>
      </form>

      <p auth-footer>
        <a routerLink="/auth/login" class="font-medium text-accent transition hover:text-blue-300">
          Volver a iniciar sesión
        </a>
      </p>
    </app-auth-card-shell>
  `,
})
export class ResetPasswordPageComponent {
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly authService = inject(AuthService);
  private readonly toastService = inject(ToastService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);

  private readonly queryToken = this.route.snapshot.queryParamMap.get('token') ?? '';
  protected readonly hasTokenInQuery = this.queryToken.trim().length > 0;

  protected readonly submitting = signal(false);
  protected readonly formError = signal<string | null>(null);

  protected readonly form = this.fb.group({
    token: [this.queryToken, [Validators.required]],
    newPassword: [
      '',
      [
        Validators.required,
        Validators.minLength(8),
        Validators.maxLength(72),
        strongPasswordValidator(),
      ],
    ],
  });

  protected hasPasswordError(): boolean {
    const control = this.form.controls.newPassword;
    return control.invalid && (control.touched || control.dirty);
  }

  protected passwordError(): string | null {
    const control = this.form.controls.newPassword;
    if (!this.hasPasswordError()) return null;
    if (control.hasError('serverError')) return String(control.getError('serverError'));
    if (control.hasError('required')) return 'La nueva contraseña es obligatoria.';
    if (control.hasError('minlength') || control.hasError('maxlength')) {
      return 'La contraseña debe tener entre 8 y 72 caracteres.';
    }
    if (control.hasError('weakPassword')) {
      return 'Debe incluir al menos una mayúscula, una minúscula y un número.';
    }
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

    const { token, newPassword } = this.form.getRawValue();
    this.submitting.set(true);

    this.authService
      .resetPassword({ token: token.trim(), newPassword })
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({
        next: (response) => {
          this.toastService.success(response.message);
          void this.router.navigate(['/auth/login']);
        },
        error: (err: unknown) => {
          const apiError = normalizeHttpError(err);
          this.formError.set(apiError.message);
          applyServerFieldErrors(this.form, apiError.fieldErrors);
        },
      });
  }
}
