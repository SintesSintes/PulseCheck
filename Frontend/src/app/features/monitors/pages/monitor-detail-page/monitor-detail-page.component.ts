import { ChangeDetectionStrategy, Component } from '@angular/core';
import { RouterLink } from '@angular/router';

@Component({
  selector: 'app-monitor-detail-page',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink],
  template: `
    <section class="space-y-4">
      <a routerLink="/monitors" class="text-sm text-accent hover:underline"
        >← Volver al dashboard</a
      >
      <h1 class="text-2xl font-semibold text-text-primary">Detalle del monitor (HU-08)</h1>
    </section>
  `,
})
export class MonitorDetailPageComponent {}
