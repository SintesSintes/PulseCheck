import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { AuthService } from '@core/services/auth.service';
import { ToastService } from '@core/services/toast.service';
import { applyServerFieldErrors, normalizeHttpError } from '@core/utils/api-error.util';
import { finalize } from 'rxjs';
import { AuthCardShellComponent } from '../../components/auth-card-shell.component';

@Component({
  selector: 'app-login-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [ReactiveFormsModule, RouterLink, AuthCardShellComponent],
  template: `
    <app-auth-card-shell
      title="Iniciar sesión"
      subtitle="Accede a tu panel de monitoreo en tiempo real"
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
        <div>
          <label for="login-email" class="block text-xs font-medium text-slate-200">
            Correo electrónico
          </label>
          <input
            id="login-email"
            type="email"
            autocomplete="email"
            formControlName="email"
            placeholder="nombre@empresa.com"
            class="mt-1.5 w-full rounded-lg border border-white/10 bg-input-bg px-3.5 py-2.5 text-sm text-white placeholder-slate-500 transition focus:border-accent focus:ring-2 focus:ring-accent/25 focus:outline-none"
            [class.border-red-500]="hasError('email')"
            [attr.aria-invalid]="hasError('email')"
          />
          @if (emailError(); as err) {
            <p class="mt-1 text-xs text-red-400">{{ err }}</p>
          }
        </div>

        <div>
          <div class="flex items-center justify-between gap-2">
            <label for="login-password" class="block text-xs font-medium text-slate-200">
              Contraseña
            </label>
            <a
              routerLink="/auth/forgot-password"
              class="text-xs font-medium text-accent transition hover:text-blue-300"
            >
              ¿Olvidaste tu contraseña?
            </a>
          </div>

          <div class="relative mt-1.5">
            <input
              id="login-password"
              [type]="showPassword() ? 'text' : 'password'"
              autocomplete="current-password"
              formControlName="password"
              placeholder="••••••••••••"
              class="w-full rounded-lg border border-white/10 bg-input-bg py-2.5 pr-10 pl-3.5 text-sm text-white placeholder-slate-500 transition focus:border-accent focus:ring-2 focus:ring-accent/25 focus:outline-none"
              [class.border-red-500]="hasError('password')"
              [attr.aria-invalid]="hasError('password')"
            />
            <button
              type="button"
              class="absolute inset-y-0 right-0 flex items-center px-3 text-slate-400 transition hover:text-slate-200"
              [attr.aria-label]="showPassword() ? 'Ocultar contraseña' : 'Mostrar contraseña'"
              (click)="togglePasswordVisibility()"
            >
              @if (showPassword()) {
                <svg
                  class="h-4 w-4"
                  viewBox="0 0 24 24"
                  fill="none"
                  stroke="currentColor"
                  stroke-width="1.8"
                >
                  <path
                    stroke-linecap="round"
                    stroke-linejoin="round"
                    d="M3 3l18 18M10.6 10.7A3 3 0 0014.3 14.4M9.9 5.1A9.8 9.8 0 0112 4.9c4.5 0 8.3 2.9 9.5 7.1a9.8 9.8 0 01-2.2 3.8M6.2 6.3A9.8 9.8 0 002.5 12c1.2 4.2 5 7.1 9.5 7.1 1.6 0 3.1-.4 4.5-1"
                  />
                </svg>
              } @else {
                <svg
                  class="h-4 w-4"
                  viewBox="0 0 24 24"
                  fill="none"
                  stroke="currentColor"
                  stroke-width="1.8"
                >
                  <path
                    stroke-linecap="round"
                    stroke-linejoin="round"
                    d="M2.5 12c1.2-4.2 5-7.1 9.5-7.1s8.3 2.9 9.5 7.1c-1.2 4.2-5 7.1-9.5 7.1s-8.3-2.9-9.5-7.1z"
                  />
                  <circle cx="12" cy="12" r="3" />
                </svg>
              }
            </button>
          </div>
          @if (passwordError(); as err) {
            <p class="mt-1 text-xs text-red-400">{{ err }}</p>
          }
        </div>

        <label class="flex cursor-pointer items-center gap-2.5 text-xs text-slate-300 select-none">
          <input
            type="checkbox"
            formControlName="rememberSession"
            class="h-4 w-4 rounded border-white/20 bg-input-bg text-accent focus:ring-accent/40"
          />
          <span>Recordar correo en este dispositivo</span>
        </label>

        <button
          type="submit"
          class="mt-2 flex w-full items-center justify-center rounded-lg bg-accent px-4 py-2.5 text-sm font-medium text-white shadow-lg shadow-blue-500/20 transition hover:bg-accent-hover focus:ring-2 focus:ring-accent/50 focus:outline-none disabled:cursor-not-allowed disabled:opacity-60"
          [disabled]="submitting()"
        >
          {{ submitting() ? 'Ingresando...' : 'Iniciar sesión' }}
        </button>
      </form>

      <p auth-footer>
        ¿No tienes una cuenta?
        <a
          routerLink="/auth/register"
          class="font-medium text-accent transition hover:text-blue-300"
        >
          Regístrate
        </a>
      </p>
    </app-auth-card-shell>
  `,
})
export class LoginPageComponent {
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly authService = inject(AuthService);
  private readonly toastService = inject(ToastService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  private readonly rememberedEmail = this.authService.getRememberedEmail();

  protected readonly showPassword = signal(false);
  protected readonly submitting = signal(false);
  protected readonly formError = signal<string | null>(null);

  protected readonly form = this.fb.group({
    email: [this.rememberedEmail, [Validators.required, Validators.email]],
    password: ['', [Validators.required, Validators.maxLength(72)]],
    rememberSession: [this.rememberedEmail.length > 0],
  });

  protected togglePasswordVisibility(): void {
    this.showPassword.update((current) => !current);
  }

  protected hasError(controlName: 'email' | 'password'): boolean {
    const control = this.form.controls[controlName];
    return control.invalid && (control.touched || control.dirty);
  }

  protected emailError(): string | null {
    const control = this.form.controls.email;
    if (!this.hasError('email')) return null;
    if (control.hasError('serverError')) return String(control.getError('serverError'));
    if (control.hasError('required')) return 'El correo electrónico es obligatorio.';
    if (control.hasError('email')) return 'Ingresá un correo electrónico válido.';
    return null;
  }

  protected passwordError(): string | null {
    const control = this.form.controls.password;
    if (!this.hasError('password')) return null;
    if (control.hasError('serverError')) return String(control.getError('serverError'));
    if (control.hasError('required')) return 'La contraseña es obligatoria.';
    if (control.hasError('maxlength')) return 'La contraseña no puede superar los 72 caracteres.';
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

    const { email, password, rememberSession } = this.form.getRawValue();
    this.submitting.set(true);

    this.authService
      .login({ email: email.trim(), password })
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({
        next: (response) => {
          this.authService.persistRememberedEmail(rememberSession ? email : null);
          this.toastService.success(`Bienvenido, ${response.user.fullName}`);
          const returnUrl = this.route.snapshot.queryParamMap.get('returnUrl');
          const safeTarget = returnUrl && returnUrl.startsWith('/') ? returnUrl : '/monitors';
          void this.router.navigateByUrl(safeTarget);
        },
        error: (err: unknown) => {
          const apiError = normalizeHttpError(err);
          this.formError.set(apiError.message);
          applyServerFieldErrors(this.form, apiError.fieldErrors);
        },
      });
  }
}
