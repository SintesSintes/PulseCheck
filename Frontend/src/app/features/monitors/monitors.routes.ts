import { type Routes } from '@angular/router';
import { MonitorsStore } from './state/monitors.store';

export const MONITORS_ROUTES: Routes = [
  {
    path: '',
    providers: [MonitorsStore],
    children: [
      {
        path: '',
        loadComponent: () =>
          import('./pages/dashboard-page/dashboard-page.component').then(
            (m) => m.DashboardPageComponent,
          ),
      },
      {
        path: ':id',
        loadComponent: () =>
          import('./pages/monitor-detail-page/monitor-detail-page.component').then(
            (m) => m.MonitorDetailPageComponent,
          ),
      },
    ],
  },
];
