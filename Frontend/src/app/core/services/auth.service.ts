import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { API_BASE_URL } from '@core/config/api.tokens';
import {
  type AuthResponse,
  type ForgotPasswordRequest,
  type LoginRequest,
  type MessageResponse,
  type RegisterRequest,
  type ResetPasswordRequest,
  type User,
} from '@core/models/auth.model';
import { type Observable, catchError, finalize, map, of, shareReplay, tap } from 'rxjs';

const REMEMBER_EMAIL_STORAGE_KEY = 'pulsecheck.remembered_email';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly apiBaseUrl = inject(API_BASE_URL);

  private readonly _accessToken = signal<string | null>(null);
  private readonly _user = signal<User | null>(null);
  private readonly _initialized = signal(false);

  private refreshInFlight$: Observable<string | null> | null = null;

  readonly user = this._user.asReadonly();
  readonly initialized = this._initialized.asReadonly();
  readonly isAuthenticated = computed(
    () => this._accessToken() !== null && this._user() !== null,
  );

  getAccessToken(): string | null {
    return this._accessToken();
  }

  getRememberedEmail(): string {
    try {
      return globalThis.localStorage?.getItem(REMEMBER_EMAIL_STORAGE_KEY) ?? '';
    } catch {
      return '';
    }
  }

  persistRememberedEmail(email: string | null): void {
    try {
      if (email && email.trim().length > 0) {
        globalThis.localStorage?.setItem(REMEMBER_EMAIL_STORAGE_KEY, email.trim());
      } else {
        globalThis.localStorage?.removeItem(REMEMBER_EMAIL_STORAGE_KEY);
      }
    } catch {
      // Ignoramos errores de almacenamiento si el navegador restringe localStorage.
    }
  }

  login(payload: LoginRequest): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>(`${this.apiBaseUrl}/auth/login`, payload, { withCredentials: true })
      .pipe(tap((response) => this.applyAuthResponse(response)));
  }

  register(payload: RegisterRequest): Observable<AuthResponse> {
    return this.http
      .post<AuthResponse>(`${this.apiBaseUrl}/auth/register`, payload, { withCredentials: true })
      .pipe(tap((response) => this.applyAuthResponse(response)));
  }

  forgotPassword(payload: ForgotPasswordRequest): Observable<MessageResponse> {
    return this.http.post<MessageResponse>(`${this.apiBaseUrl}/auth/forgot-password`, payload);
  }

  resetPassword(payload: ResetPasswordRequest): Observable<MessageResponse> {
    return this.http.post<MessageResponse>(`${this.apiBaseUrl}/auth/reset-password`, payload);
  }

  refreshSession(): Observable<string | null> {
    if (this.refreshInFlight$) {
      return this.refreshInFlight$;
    }

    const request$ = this.http
      .post<AuthResponse>(`${this.apiBaseUrl}/auth/refresh`, {}, { withCredentials: true })
      .pipe(
        tap((response) => this.applyAuthResponse(response)),
        map((response) => response.accessToken),
        catchError(() => {
          this.clearSession();
          return of(null);
        }),
        finalize(() => {
          this.refreshInFlight$ = null;
        }),
        shareReplay(1),
      );

    this.refreshInFlight$ = request$;
    return request$;
  }

  restoreSessionOnStartup(): Observable<void> {
    return this.refreshSession().pipe(
      map(() => undefined),
      finalize(() => this._initialized.set(true)),
    );
  }

  logout(redirectToLogin = true): Observable<void> {
    const hadToken = this._accessToken() !== null;
    const request$ = hadToken
      ? this.http
          .post<void>(`${this.apiBaseUrl}/auth/logout`, {}, { withCredentials: true })
          .pipe(catchError(() => of(undefined)))
      : of(undefined);

    return request$.pipe(
      finalize(() => {
        this.clearSession();
        if (redirectToLogin) {
          void this.router.navigate(['/auth/login']);
        }
      }),
    );
  }

  clearSession(): void {
    this._accessToken.set(null);
    this._user.set(null);
  }

  private applyAuthResponse(response: AuthResponse): void {
    this._accessToken.set(response.accessToken);
    this._user.set(response.user);
  }
}
