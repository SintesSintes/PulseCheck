import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { API_BASE_URL } from '@core/config/api.tokens';
import { type HistorySummary } from '@core/models/history.model';
import {
  type CreateMonitorRequest,
  type Monitor,
  type UpdateMonitorRequest,
} from '@core/models/monitor.model';
import { type Observable } from 'rxjs';

@Injectable({ providedIn: 'root' })
export class MonitorService {
  private readonly http = inject(HttpClient);
  private readonly apiBaseUrl = inject(API_BASE_URL);

  findAll(): Observable<Monitor[]> {
    return this.http.get<Monitor[]>(`${this.apiBaseUrl}/monitors`);
  }

  findById(id: string): Observable<Monitor> {
    return this.http.get<Monitor>(`${this.apiBaseUrl}/monitors/${encodeURIComponent(id)}`);
  }

  create(payload: CreateMonitorRequest): Observable<Monitor> {
    return this.http.post<Monitor>(`${this.apiBaseUrl}/monitors`, payload);
  }

  update(id: string, payload: UpdateMonitorRequest): Observable<Monitor> {
    return this.http.put<Monitor>(`${this.apiBaseUrl}/monitors/${encodeURIComponent(id)}`, payload);
  }

  toggle(id: string): Observable<Monitor> {
    return this.http.patch<Monitor>(
      `${this.apiBaseUrl}/monitors/${encodeURIComponent(id)}/toggle`,
      {},
    );
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.apiBaseUrl}/monitors/${encodeURIComponent(id)}`);
  }

  getHistory(id: string, limit?: number): Observable<HistorySummary> {
    let params = new HttpParams();
    if (limit !== undefined && limit > 0) {
      params = params.set('limit', limit);
    }

    return this.http.get<HistorySummary>(
      `${this.apiBaseUrl}/monitors/${encodeURIComponent(id)}/history`,
      { params },
    );
  }
}
