import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { type Monitor } from '@core/models/monitor.model';
import { type MonitorCheckEvent, type SseConnectionState } from '@core/models/sse.model';
import { MonitorService } from '@core/services/monitor.service';
import { SseService } from '@core/services/sse.service';
import { ToastService } from '@core/services/toast.service';
import { Subject, of } from 'rxjs';
import { MonitorsStore } from './monitors.store';

const MOCK_MONITORS: Monitor[] = [
  {
    id: 'm-1',
    name: 'API Pagos',
    url: 'https://pagos.ejemplo.com/health',
    intervalSeconds: 60,
    timeoutMs: 3000,
    expectedStatusCode: 200,
    active: true,
    lastStatus: 'UP',
    lastLatencyMs: 120,
    lastCheckedAt: '2026-12-15T20:00:00Z',
    createdAt: '2026-12-15T19:00:00Z',
    updatedAt: '2026-12-15T20:00:00Z',
  },
  {
    id: 'm-2',
    name: 'Sync Legacy',
    url: 'https://legacy.ejemplo.com/sync',
    intervalSeconds: 120,
    timeoutMs: 5000,
    expectedStatusCode: 200,
    active: false,
    lastStatus: 'DOWN',
    lastLatencyMs: null,
    lastCheckedAt: '2026-12-15T19:50:00Z',
    createdAt: '2026-12-15T18:00:00Z',
    updatedAt: '2026-12-15T19:50:00Z',
  },
];

describe('MonitorsStore', () => {
  let store: MonitorsStore;
  let events$: Subject<MonitorCheckEvent>;
  let sseState: ReturnType<typeof signal<SseConnectionState>>;
  let monitorServiceSpy: {
    findAll: ReturnType<typeof vi.fn>;
    toggle: ReturnType<typeof vi.fn>;
    delete: ReturnType<typeof vi.fn>;
    create: ReturnType<typeof vi.fn>;
    update: ReturnType<typeof vi.fn>;
  };

  beforeEach(() => {
    events$ = new Subject<MonitorCheckEvent>();
    sseState = signal<SseConnectionState>('disconnected');

    monitorServiceSpy = {
      findAll: vi.fn(() => of(MOCK_MONITORS)),
      toggle: vi.fn((id: string) =>
        of({
          ...MOCK_MONITORS[1]!,
          id,
          active: true,
        }),
      ),
      delete: vi.fn(() => of(undefined)),
      create: vi.fn(),
      update: vi.fn(),
    };

    TestBed.configureTestingModule({
      providers: [
        MonitorsStore,
        ToastService,
        { provide: MonitorService, useValue: monitorServiceSpy },
        {
          provide: SseService,
          useValue: {
            connectionState: sseState.asReadonly(),
            events$: events$.asObservable(),
            connect: vi.fn(() => sseState.set('live')),
            disconnect: vi.fn(() => sseState.set('disconnected')),
          },
        },
      ],
    });

    store = TestBed.inject(MonitorsStore);
  });

  it('loads monitors, computes summary KPIs, and applies live SSE updates', () => {
    store.ensureInitialized();

    expect(store.monitors()).toHaveLength(2);
    expect(store.summary()).toEqual({
      total: 2,
      activeCount: 1,
      up: 1,
      down: 0,
      timeout: 0,
      downOrTimeout: 0,
      paused: 1,
      pending: 0,
      upPercentage: '50.0%',
    });

    events$.next({
      monitorId: 'm-1',
      status: 'TIMEOUT',
      httpStatusCode: null,
      latencyMs: 3005,
      checkedAt: '2026-12-15T20:01:00Z',
    });

    const updated = store.monitors().find((m) => m.id === 'm-1');
    expect(updated?.lastStatus).toBe('TIMEOUT');
    expect(updated?.lastLatencyMs).toBe(3005);
    expect(store.summary().timeout).toBe(1);
    expect(store.summary().downOrTimeout).toBe(1);
  });

  it('filters monitors by search query and display status', () => {
    store.ensureInitialized();

    store.setSearchQuery('pagos');
    expect(store.filteredMonitors().map((m) => m.id)).toEqual(['m-1']);

    store.setSearchQuery('');
    store.setStatusFilter('PAUSED');
    expect(store.filteredMonitors().map((m) => m.id)).toEqual(['m-2']);
  });

  it('resyncs list via GET /monitors when SSE recovers from reconnecting to live', () => {
    store.ensureInitialized();
    expect(monitorServiceSpy.findAll).toHaveBeenCalledTimes(1);

    sseState.set('reconnecting');
    TestBed.flushEffects();
    sseState.set('live');
    TestBed.flushEffects();

    expect(monitorServiceSpy.findAll).toHaveBeenCalledTimes(2);
  });
});
