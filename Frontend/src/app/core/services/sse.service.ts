import { HttpClient } from '@angular/common/http';
import { DestroyRef, Injectable, inject, signal } from '@angular/core';
import { API_BASE_URL } from '@core/config/api.tokens';
import {
  type MonitorCheckEvent,
  type SseConnectionState,
  type StreamTicketResponse,
} from '@core/models/sse.model';
import { Subject, type Subscription, type Observable } from 'rxjs';

const MONITOR_CHECK_EVENT = 'monitor-check';
const BASE_RECONNECT_DELAY_MS = 1000;
const MAX_RECONNECT_DELAY_MS = 30000;

@Injectable({ providedIn: 'root' })
export class SseService {
  private readonly http = inject(HttpClient);
  private readonly apiBaseUrl = inject(API_BASE_URL);
  private readonly destroyRef = inject(DestroyRef);

  private readonly _connectionState = signal<SseConnectionState>('disconnected');
  private readonly _events$ = new Subject<MonitorCheckEvent>();

  private eventSource: EventSource | null = null;
  private ticketSubscription: Subscription | null = null;
  private reconnectTimer: ReturnType<typeof setTimeout> | null = null;
  private reconnectAttempt = 0;
  private manuallyDisconnected = true;

  readonly connectionState = this._connectionState.asReadonly();
  readonly events$: Observable<MonitorCheckEvent> = this._events$.asObservable();

  constructor() {
    this.destroyRef.onDestroy(() => {
      this.disconnect();
      this._events$.complete();
    });
  }

  connect(): void {
    if (!this.manuallyDisconnected && (this.eventSource || this.ticketSubscription)) {
      return;
    }

    this.manuallyDisconnected = false;
    this.reconnectAttempt = 0;
    this._connectionState.set('connecting');
    this.openStreamWithFreshTicket();
  }

  disconnect(): void {
    this.manuallyDisconnected = true;
    this.clearReconnectTimer();
    this.ticketSubscription?.unsubscribe();
    this.ticketSubscription = null;
    this.closeEventSource();
    this._connectionState.set('disconnected');
  }

  private openStreamWithFreshTicket(): void {
    if (this.manuallyDisconnected) {
      return;
    }

    this.ticketSubscription?.unsubscribe();
    this.closeEventSource();

    this.ticketSubscription = this.http
      .post<StreamTicketResponse>(`${this.apiBaseUrl}/monitors/stream-ticket`, {})
      .subscribe({
        next: ({ ticket }) => {
          this.ticketSubscription = null;
          if (!this.manuallyDisconnected) {
            this.attachEventSource(ticket);
          }
        },
        error: () => {
          this.ticketSubscription = null;
          this.scheduleReconnect();
        },
      });
  }

  private attachEventSource(ticket: string): void {
    const streamUrl = `${this.apiBaseUrl}/monitors/stream?ticket=${encodeURIComponent(ticket)}`;
    const source = new EventSource(streamUrl, { withCredentials: true });
    this.eventSource = source;

    source.onopen = () => {
      this.reconnectAttempt = 0;
      this._connectionState.set('live');
    };

    source.addEventListener(MONITOR_CHECK_EVENT, (event: MessageEvent<string>) => {
      const parsed = this.parseCheckEvent(event.data);
      if (parsed) {
        this._events$.next(parsed);
      }
    });

    source.onerror = () => {
      this.closeEventSource();
      this.scheduleReconnect();
    };
  }

  private scheduleReconnect(): void {
    if (this.manuallyDisconnected) {
      return;
    }

    this._connectionState.set('reconnecting');
    this.clearReconnectTimer();

    const exponentialDelay = Math.min(
      BASE_RECONNECT_DELAY_MS * 2 ** this.reconnectAttempt,
      MAX_RECONNECT_DELAY_MS,
    );
    const jitter = Math.floor(Math.random() * 500);
    this.reconnectAttempt++;

    this.reconnectTimer = globalThis.setTimeout(() => {
      this.reconnectTimer = null;
      this.openStreamWithFreshTicket();
    }, exponentialDelay + jitter);
  }

  private closeEventSource(): void {
    if (this.eventSource) {
      this.eventSource.onopen = null;
      this.eventSource.onerror = null;
      this.eventSource.close();
      this.eventSource = null;
    }
  }

  private clearReconnectTimer(): void {
    if (this.reconnectTimer !== null) {
      globalThis.clearTimeout(this.reconnectTimer);
      this.reconnectTimer = null;
    }
  }

  private parseCheckEvent(rawData: string): MonitorCheckEvent | null {
    try {
      const candidate: unknown = JSON.parse(rawData);
      if (
        typeof candidate === 'object' &&
        candidate !== null &&
        'monitorId' in candidate &&
        'status' in candidate &&
        typeof candidate.monitorId === 'string' &&
        typeof candidate.status === 'string'
      ) {
        return candidate as MonitorCheckEvent;
      }
      return null;
    } catch {
      return null;
    }
  }
}
