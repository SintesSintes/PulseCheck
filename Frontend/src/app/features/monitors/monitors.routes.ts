import { type Routes } from '@angular/router';

export const MONITORS_ROUTES: Routes = [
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
];
