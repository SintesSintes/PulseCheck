import { Pipe, type PipeTransform } from '@angular/core';

@Pipe({
  name: 'latency',
  pure: true,
})
export class LatencyPipe implements PipeTransform {
  transform(latencyMs: number | null | undefined): string {
    if (latencyMs === null || latencyMs === undefined || !Number.isFinite(latencyMs)) {
      return '—';
    }
    return `${Math.round(latencyMs)} ms`;
  }
}
