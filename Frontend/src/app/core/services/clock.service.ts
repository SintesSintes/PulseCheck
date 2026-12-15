import { DestroyRef, Injectable, inject, signal } from '@angular/core';

@Injectable({ providedIn: 'root' })
export class ClockService {
  private readonly destroyRef = inject(DestroyRef);
  private readonly _nowMs = signal(Date.now());

  readonly nowMs = this._nowMs.asReadonly();

  constructor() {
    const timerId = globalThis.setInterval(() => {
      this._nowMs.set(Date.now());
    }, 1000);

    this.destroyRef.onDestroy(() => {
      globalThis.clearInterval(timerId);
    });
  }
}
