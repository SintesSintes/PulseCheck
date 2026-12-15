import { ChangeDetectionStrategy, Component, input } from '@angular/core';

@Component({
  selector: 'app-brand-logo',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="inline-flex items-center gap-2.5 select-none">
      <div
        class="relative flex h-9 w-9 items-center justify-center rounded-xl border border-white/10 bg-[#151e2e] shadow-inner"
      >
        <svg
          class="h-5 w-5 text-accent"
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          stroke-width="2"
          aria-hidden="true"
        >
          <path
            stroke-linecap="round"
            stroke-linejoin="round"
            d="M3.5 12h3.5l2.2-5 3.6 10 2.3-5h5.4"
          />
        </svg>
        <span
          class="absolute -top-0.5 -right-0.5 h-2.5 w-2.5 rounded-full border-2 border-surface bg-emerald-400"
          aria-hidden="true"
        ></span>
      </div>
      <span class="font-semibold tracking-tight text-text-primary" [class]="textSizeClass()">
        PulseCheck
      </span>
    </div>
  `,
})
export class BrandLogoComponent {
  readonly size = input<'sm' | 'md'>('md');

  protected textSizeClass(): string {
    return this.size() === 'sm' ? 'text-base' : 'text-lg';
  }
}
