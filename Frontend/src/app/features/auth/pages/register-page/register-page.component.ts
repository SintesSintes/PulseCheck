import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '@core/services/auth.service';
import { ToastService } from '@core/services/toast.service';
import { applyServerFieldErrors, normalizeHttpError } from '@core/utils/api-error.util';
import { passwordStrengthScore, strongPasswordValidator } from '@core/utils/monitor.validators';
import { finalize } from 'rxjs';
import { AuthCardShellComponent } from '../../components/auth-card-shell.component';

@Component({
  selector: 'app-register-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [ReactiveFormsModule, RouterLink, AuthCardShellComponent],
  template: `
    <app-auth-card-shell
      title="Crear cuenta"
      subtitle="Comienza a monitorear tus endpoints en segundos"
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
          <label for="register-full-name" class="block text-xs font-medium text-slate-200">
            Nombre completo
          </label>
          <input
            id="register-full-name"
            type="text"
            autocomplete="name"
            formControlName="fullName"
            placeholder="Ej. Ana García"
            class="mt-1.5 w-full rounded-lg border border-white/10 bg-input-bg px-3.5 py-2.5 text-sm text-white placeholder-slate-500 transition focus:border-accent focus:ring-2 focus:ring-accent/25 focus:outline-none"
            [class.border-red-500]="hasError('fullName')"
            [attr.aria-invalid]="hasError('fullName')"
          />
          @if (fullNameError(); as err) {
            <p class="mt-1 text-xs text-red-400">{{ err }}</p>
          }
        </div>

        <div>
          <label for="register-email" class="block text-xs font-medium text-slate-200">
            Correo electrónico
          </label>
          <input
            id="register-email"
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
          <label for="register-password" class="block text-xs font-medium text-slate-200">
            Contraseña
          </label>
          <div class="relative mt-1.5">
            <input
              id="register-password"
              [type]="showPassword() ? 'text' : 'password'"
              autocomplete="new-password"
              formControlName="password"
              placeholder="••••••••"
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

          <div class="mt-2.5 grid grid-cols-3 gap-1.5" aria-hidden="true">
            @for (segment of [1, 2, 3]; track segment) {
              <div
                class="h-1 rounded-full transition-colors"
                [class]="strengthSegmentClass(segment)"
              ></div>
            }
          </div>
          <p class="mt-1.5 font-mono text-[11px] text-slate-400">
            Mínimo 8 caracteres, mayúscula, minúscula y número
          </p>

          @if (passwordError(); as err) {
            <p class="mt-1 text-xs text-red-400">{{ err }}</p>
          }
        </div>

        <button
          type="submit"
          class="mt-2 flex w-full items-center justify-center rounded-lg bg-accent px-4 py-2.5 text-sm font-medium text-white shadow-lg shadow-blue-500/20 transition hover:bg-accent-hover focus:ring-2 focus:ring-accent/50 focus:outline-none disabled:cursor-not-allowed disabled:opacity-60"
          [disabled]="submitting()"
        >
          {{ submitting() ? 'Creando cuenta...' : 'Crear cuenta' }}
        </button>
      </form>

      <p auth-footer>
        ¿Ya tienes una cuenta?
        <a routerLink="/auth/login" class="font-medium text-accent transition hover:text-blue-300">
          Inicia sesión
        </a>
      </p>
    </app-auth-card-shell>
  `,
})
export class RegisterPageComponent {
  private readonly fb = inject(NonNullableFormBuilder);
  private readonly authService = inject(AuthService);
  private readonly toastService = inject(ToastService);
  private readonly router = inject(Router);

  protected readonly showPassword = signal(false);
  protected readonly submitting = signal(false);
  protected readonly formError = signal<string | null>(null);

  protected readonly form = this.fb.group({
    fullName: ['', [Validators.required, Validators.minLength(2), Validators.maxLength(100)]],
    email: ['', [Validators.required, Validators.email, Validators.maxLength(254)]],
    password: [
      '',
      [
        Validators.required,
        Validators.minLength(8),
        Validators.maxLength(72),
        strongPasswordValidator(),
      ],
    ],
  });

  private readonly passwordValue = toSignal(this.form.controls.password.valueChanges, {
    initialValue: '',
  });
  protected readonly passwordScore = computed(() => passwordStrengthScore(this.passwordValue()));

  protected togglePasswordVisibility(): void {
    this.showPassword.update((current) => !current);
  }

  protected strengthSegmentClass(segment: number): string {
    const score = this.passwordScore();
    if (score < segment) {
      return 'bg-white/10';
    }
    if (score === 1) return 'bg-red-500';
    if (score === 2) return 'bg-amber-400';
    return 'bg-emerald-400';
  }

  protected hasError(controlName: 'fullName' | 'email' | 'password'): boolean {
    const control = this.form.controls[controlName];
    return control.invalid && (control.touched || control.dirty);
  }

  protected fullNameError(): string | null {
    const control = this.form.controls.fullName;
    if (!this.hasError('fullName')) return null;
    if (control.hasError('serverError')) return String(control.getError('serverError'));
    if (control.hasError('required')) return 'El nombre completo es obligatorio.';
    if (control.hasError('minlength') || control.hasError('maxlength')) {
      return 'El nombre completo debe tener entre 2 y 100 caracteres.';
    }
    return null;
  }

  protected emailError(): string | null {
    const control = this.form.controls.email;
    if (!this.hasError('email')) return null;
    if (control.hasError('serverError')) return String(control.getError('serverError'));
    if (control.hasError('required')) return 'El correo electrónico es obligatorio.';
    if (control.hasError('email')) return 'El formato del correo electrónico no es válido.';
    if (control.hasError('maxlength')) return 'El correo no puede superar los 254 caracteres.';
    return null;
  }

  protected passwordError(): string | null {
    const control = this.form.controls.password;
    if (!this.hasError('password')) return null;
    if (control.hasError('serverError')) return String(control.getError('serverError'));
    if (control.hasError('required')) return 'La contraseña es obligatoria.';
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

    const { fullName, email, password } = this.form.getRawValue();
    this.submitting.set(true);

    this.authService
      .register({ fullName: fullName.trim(), email: email.trim(), password })
      .pipe(finalize(() => this.submitting.set(false)))
      .subscribe({
        next: (response) => {
          this.toastService.success(`Cuenta creada. ¡Bienvenido, ${response.user.fullName}!`);
          void this.router.navigate(['/monitors']);
        },
        error: (err: unknown) => {
          const apiError = normalizeHttpError(err);
          this.formError.set(apiError.message);
          applyServerFieldErrors(this.form, apiError.fieldErrors);
        },
      });
  }
}
