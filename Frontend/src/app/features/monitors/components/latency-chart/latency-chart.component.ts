import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  type ElementRef,
  afterNextRender,
  computed,
  effect,
  inject,
  input,
  viewChild,
} from '@angular/core';
import { type CheckResult } from '@core/models/history.model';
import { LineChart, type LineSeriesOption } from 'echarts/charts';
import {
  GridComponent,
  type GridComponentOption,
  TooltipComponent,
  type TooltipComponentOption,
} from 'echarts/components';
import * as echarts from 'echarts/core';
import { CanvasRenderer } from 'echarts/renderers';

echarts.use([LineChart, GridComponent, TooltipComponent, CanvasRenderer]);

type LatencyChartOption = echarts.ComposeOption<
  LineSeriesOption | GridComponentOption | TooltipComponentOption
>;

function formatShortTime(isoDate: string): string {
  const date = new Date(isoDate);
  if (!Number.isFinite(date.getTime())) {
    return isoDate;
  }
  return date.toLocaleTimeString('es-AR', {
    hour: '2-digit',
    minute: '2-digit',
    second: '2-digit',
  });
}

@Component({
  selector: 'app-latency-chart',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="rounded-xl border border-border-subtle bg-surface p-5">
      <div class="mb-4 flex items-center justify-between gap-2">
        <div>
          <h2 class="text-base font-semibold text-white">Historial de latencia</h2>
          <p class="text-xs text-text-secondary">Evolución cronológica en milisegundos</p>
        </div>
        <span class="font-mono text-xs text-text-muted">{{ points().length }} muestras</span>
      </div>

      @if (points().length === 0) {
        <div
          class="flex h-64 items-center justify-center rounded-lg border border-dashed border-border-subtle text-sm text-text-secondary"
        >
          Aún no hay chequeos registrados para graficar.
        </div>
      } @else {
        <div
          #chartContainer
          class="h-72 w-full"
          role="img"
          aria-label="Gráfico de líneas de latencia del monitor"
        ></div>
      }
    </div>
  `,
})
export class LatencyChartComponent {
  private readonly destroyRef = inject(DestroyRef);
  private readonly chartContainer = viewChild<ElementRef<HTMLDivElement>>('chartContainer');

  readonly points = input<readonly CheckResult[]>([]);

  private readonly chronologicalPoints = computed(() => [...this.points()].reverse());

  private chartInstance: echarts.ECharts | null = null;
  private resizeObserver: ResizeObserver | null = null;

  constructor() {
    afterNextRender(() => {
      this.syncChart();
    });

    effect(() => {
      this.chronologicalPoints();
      this.chartContainer();
      this.syncChart();
    });

    this.destroyRef.onDestroy(() => {
      this.disposeChart();
    });
  }

  private syncChart(): void {
    const containerRef = this.chartContainer();
    const data = this.chronologicalPoints();

    if (!containerRef || data.length === 0) {
      this.disposeChart();
      return;
    }

    const element = containerRef.nativeElement;
    if (!this.chartInstance) {
      this.chartInstance = echarts.init(element);
      this.resizeObserver = new ResizeObserver(() => {
        this.chartInstance?.resize();
      });
      this.resizeObserver.observe(element);
    }

    const labels = data.map((point) => formatShortTime(point.checkedAt));
    const values = data.map((point) => point.latencyMs ?? 0);

    const option: LatencyChartOption = {
      backgroundColor: 'transparent',
      grid: {
        top: 16,
        right: 16,
        bottom: 28,
        left: 48,
      },
      tooltip: {
        trigger: 'axis',
        backgroundColor: '#171f2e',
        borderColor: 'rgba(255,255,255,0.12)',
        textStyle: {
          color: '#f8fafc',
          fontSize: 12,
        },
        formatter: (rawParams) => {
          const params = Array.isArray(rawParams) ? rawParams[0] : rawParams;
          const index = typeof params?.dataIndex === 'number' ? params.dataIndex : -1;
          const item = index >= 0 ? data[index] : undefined;
          if (!item) {
            return '';
          }
          const latencyLabel = item.latencyMs !== null ? `${item.latencyMs} ms` : 'Sin respuesta';
          const statusCode = item.httpStatusCode !== null ? ` · HTTP ${item.httpStatusCode}` : '';
          return `
            <div style="font-family: Inter, sans-serif;">
              <div style="color:#94a3b8;font-size:11px;">${formatShortTime(item.checkedAt)}</div>
              <div style="margin-top:4px;font-weight:600;">${latencyLabel}</div>
              <div style="font-size:11px;color:#cbd5e1;">Estado: ${item.status}${statusCode}</div>
            </div>
          `;
        },
      },
      xAxis: {
        type: 'category',
        boundaryGap: false,
        data: labels,
        axisLine: { lineStyle: { color: 'rgba(255,255,255,0.1)' } },
        axisLabel: { color: '#94a3b8', fontSize: 11 },
      },
      yAxis: {
        type: 'value',
        axisLabel: {
          color: '#94a3b8',
          fontSize: 11,
          formatter: '{value} ms',
        },
        splitLine: { lineStyle: { color: 'rgba(255,255,255,0.06)', type: 'dashed' } },
      },
      series: [
        {
          name: 'Latencia',
          type: 'line',
          smooth: 0.25,
          showSymbol: data.length <= 30,
          symbolSize: 6,
          data: values,
          lineStyle: {
            color: '#478bff',
            width: 2,
          },
          itemStyle: {
            color: '#478bff',
          },
          areaStyle: {
            color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
              { offset: 0, color: 'rgba(71, 139, 255, 0.28)' },
              { offset: 1, color: 'rgba(71, 139, 255, 0.01)' },
            ]),
          },
        },
      ],
    };

    this.chartInstance.setOption(option, true);
  }

  private disposeChart(): void {
    this.resizeObserver?.disconnect();
    this.resizeObserver = null;
    this.chartInstance?.dispose();
    this.chartInstance = null;
  }
}
