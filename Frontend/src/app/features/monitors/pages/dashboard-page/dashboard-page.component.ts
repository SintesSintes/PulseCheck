import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { AuthService } from '@core/services/auth.service';
import { EmptyStateComponent } from '@shared/ui/empty-state/empty-state.component';
import { MonitorsStore } from '../../state/monitors.store';
import { MonitorSummaryBarComponent } from '../../components/monitor-summary-bar/monitor-summary-bar.component';

@Component({
  selector: 'app-dashboard-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  providers: [MonitorsStore],
  imports: [EmptyStateComponent, MonitorSummaryBarComponent],
  template: `
    <section class="space-y-6">
      <header class="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 class="text-2xl font-semibold tracking-tight text-text-primary">Monitores</h1>
          <p class="mt-1 text-sm text-text-secondary">
            Sesión iniciada como {{ authService.user()?.fullName }} ({{
              authService.user()?.email
            }}).
          </p>
        </div>
      </header>

      <app-monitor-summary-bar [summary]="store.summary()" />

      <app-empty-state
        title="Dashboard listo para HU-07 y HU-08"
        description="La arquitectura base, autenticación y estructura modular ya están activas. El siguiente paso es conectar la grilla de tarjetas en vivo (SSE), el CRUD y el gráfico ECharts."
      />
    </section>
  `,
})
export class DashboardPageComponent {
  protected readonly authService = inject(AuthService);
  protected readonly store = inject(MonitorsStore);
}
