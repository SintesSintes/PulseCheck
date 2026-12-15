import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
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
          <app-connection-badge [state]="sseService.connectionState()" />
        </div>

        <div class="flex items-center gap-4">
          @if (authService.user(); as currentUser) {
            <div class="hidden text-right sm:block">
              <p class="text-sm font-medium text-text-primary">{{ currentUser.fullName }}</p>
              <p class="text-xs text-text-secondary">{{ currentUser.email }}</p>
            </div>
          }

          <button
            type="button"
            class="inline-flex items-center gap-2 rounded-lg border border-border-default bg-surface-elevated px-3 py-1.5 text-xs font-medium text-text-secondary transition hover:border-white/20 hover:text-text-primary disabled:opacity-50"
            [disabled]="loggingOut()"
            (click)="onLogout()"
          >
            {{ loggingOut() ? 'Saliendo...' : 'Cerrar sesión' }}
          </button>
        </div>
      </div>
    </header>
  `,
})
export class TopbarComponent {
  protected readonly authService = inject(AuthService);
  protected readonly sseService = inject(SseService);
  protected readonly loggingOut = signal(false);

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
