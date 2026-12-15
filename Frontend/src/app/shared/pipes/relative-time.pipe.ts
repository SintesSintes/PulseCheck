import { Pipe, type PipeTransform, inject } from '@angular/core';
import { ClockService } from '@core/services/clock.service';

@Pipe({
  name: 'relativeTime',
  pure: false,
})
export class RelativeTimePipe implements PipeTransform {
  private readonly clock = inject(ClockService);

  transform(isoDate: string | null | undefined, referenceNowMs?: number): string {
    if (!isoDate) {
      return 'Sin chequeos';
    }

    const parsedMs = Date.parse(isoDate);
    if (!Number.isFinite(parsedMs)) {
      return 'Fecha inválida';
    }

    const nowMs = referenceNowMs ?? this.clock.nowMs();
    const diffSeconds = Math.max(0, Math.floor((nowMs - parsedMs) / 1000));

    if (diffSeconds < 5) {
      return 'justo ahora';
    }
    if (diffSeconds < 60) {
      return `hace ${diffSeconds} s`;
    }

    const diffMinutes = Math.floor(diffSeconds / 60);
    if (diffMinutes < 60) {
      return `hace ${diffMinutes} min`;
    }

    const diffHours = Math.floor(diffMinutes / 60);
    if (diffHours < 24) {
      return `hace ${diffHours} h`;
    }

    const diffDays = Math.floor(diffHours / 24);
    return `hace ${diffDays} d`;
  }
}
