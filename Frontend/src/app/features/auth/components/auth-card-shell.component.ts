import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { BrandLogoComponent } from '@shared/ui/brand-logo/brand-logo.component';

@Component({
  selector: 'app-auth-card-shell',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [BrandLogoComponent],
  template: `
    <main class="pc-auth-grid-bg flex min-h-screen flex-col items-center justify-center px-4 py-10">
      <div
        class="w-full max-w-[420px] rounded-2xl border border-white/10 bg-[#111723]/95 p-7 shadow-2xl sm:p-8"
      >
        <div class="flex justify-center">
          <app-brand-logo />
        </div>

        <header class="mt-6 text-center">
          <h1 class="text-2xl font-semibold tracking-tight text-white">{{ title() }}</h1>
          <p class="mt-1.5 text-sm text-slate-400">{{ subtitle() }}</p>
        </header>

        <div class="mt-7">
          <ng-content />
        </div>
      </div>

      <div class="mt-6 text-center text-sm text-slate-400">
        <ng-content select="[auth-footer]" />
      </div>
    </main>
  `,
})
export class AuthCardShellComponent {
  readonly title = input.required<string>();
  readonly subtitle = input.required<string>();
}
