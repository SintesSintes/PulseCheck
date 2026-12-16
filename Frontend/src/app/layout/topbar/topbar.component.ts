import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '@core/services/auth.service';
import { SseService } from '@core/services/sse.service';
import { BrandLogoComponent } from '@shared/ui/brand-logo/brand-logo.component';
import { ConnectionBadgeComponent } from '@shared/ui/connection-badge/connection-badge.component';

@Component({
  selector: 'app-topbar',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, BrandLogoComponent, ConnectionBadgeComponent],
  template: `
    <header class="sticky top-0 z-30 border-b border-border-subtle bg-surface/85 backdrop-blur-md">
      <div
        class="mx-auto flex h-16 max-w-7xl items-center justify-between gap-4 px-4 sm:px-6 lg:px-8"
      >
        <div class="flex items-center gap-4">
          <a routerLink="/monitors" class="focus:outline-none">
            <app-brand-logo size="sm" />
          </a>
        </div>

        <div class="flex items-center gap-3">
          <app-connection-badge [state]="sseService.connectionState()" />

          <button
            type="button"
            class="inline-flex items-center gap-1.5 rounded-lg bg-accent px-3.5 py-2 text-xs font-semibold text-white shadow-md shadow-blue-500/20 transition hover:bg-accent-hover focus:ring-2 focus:ring-accent/50 focus:outline-none sm:text-sm"
            (click)="onCreateMonitor()"
          >
            <svg
              class="h-4 w-4"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              stroke-width="2.2"
            >
              <path stroke-linecap="round" stroke-linejoin="round" d="M12 5v14M5 12h14" />
            </svg>
            <span>Nuevo Monitor</span>
          </button>

          @if (authService.user(); as currentUser) {
            <div class="hidden border-l border-border-subtle pl-3 text-right md:block">
              <p class="text-xs font-medium text-text-primary">{{ currentUser.fullName }}</p>
              <p class="text-[11px] text-text-secondary">{{ currentUser.email }}</p>
            </div>
          }

          <button
            type="button"
            class="inline-flex items-center rounded-lg border border-border-default bg-surface-elevated px-2.5 py-1.5 text-xs font-medium text-text-secondary transition hover:border-white/20 hover:text-text-primary disabled:opacity-50"
            [disabled]="loggingOut()"
            (click)="onLogout()"
          >
            {{ loggingOut() ? 'Saliendo...' : 'Salir' }}
          </button>
        </div>
      </div>
    </header>
  `,
})
export class TopbarComponent {
  protected readonly authService = inject(AuthService);
  protected readonly sseService = inject(SseService);
  private readonly router = inject(Router);
  protected readonly loggingOut = signal(false);

  protected onCreateMonitor(): void {
    void this.router.navigate(['/monitors'], { queryParams: { create: '1' } });
  }

  protected onLogout(): void {
    if (this.loggingOut()) {
      return;
    }

    this.loggingOut.set(true);
    this.sseService.disconnect();
    this.authService.logout().subscribe({
      complete: () => this.loggingOut.set(false),
    });
  }
}
