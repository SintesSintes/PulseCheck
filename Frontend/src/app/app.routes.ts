import { type Routes } from '@angular/router';
import { authGuard } from '@core/guards/auth.guard';
import { guestGuard } from '@core/guards/guest.guard';
import { AppShellComponent } from '@layout/app-shell/app-shell.component';

export const routes: Routes = [
  {
    path: 'auth',
    canActivate: [guestGuard],
    loadChildren: () => import('@features/auth/auth.routes').then((m) => m.AUTH_ROUTES),
  },
  {
    path: 'reset-password',
    canActivate: [guestGuard],
    loadComponent: () =>
      import('@features/auth/pages/reset-password-page/reset-password-page.component').then(
        (m) => m.ResetPasswordPageComponent,
      ),
  },
  {
    path: '',
    component: AppShellComponent,
    canActivate: [authGuard],
    children: [
      {
        path: 'monitors',
        loadChildren: () =>
          import('@features/monitors/monitors.routes').then((m) => m.MONITORS_ROUTES),
      },
      {
        path: '',
        pathMatch: 'full',
        redirectTo: 'monitors',
      },
    ],
  },
  {
    path: '**',
    redirectTo: 'monitors',
  },
];
