import { Injectable, signal } from '@angular/core';

export type ToastVariant = 'success' | 'error' | 'info';

export interface ToastMessage {
  readonly id: number;
  readonly variant: ToastVariant;
  readonly message: string;
}

@Injectable({ providedIn: 'root' })
export class ToastService {
  private nextId = 1;
  private readonly _toasts = signal<readonly ToastMessage[]>([]);

  readonly toasts = this._toasts.asReadonly();

  success(message: string, durationMs = 3500): void {
    this.show('success', message, durationMs);
  }

  error(message: string, durationMs = 5000): void {
    this.show('error', message, durationMs);
  }

  info(message: string, durationMs = 3500): void {
    this.show('info', message, durationMs);
  }

  show(variant: ToastVariant, message: string, durationMs = 4000): void {
    const id = this.nextId++;
    this._toasts.update((list) => [...list, { id, variant, message }]);

    if (durationMs > 0) {
      globalThis.setTimeout(() => this.dismiss(id), durationMs);
    }
  }

  dismiss(id: number): void {
    this._toasts.update((list) => list.filter((toast) => toast.id !== id));
  }
}
