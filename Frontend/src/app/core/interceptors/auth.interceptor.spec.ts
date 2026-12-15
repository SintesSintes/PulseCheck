import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { type AuthResponse } from '@core/models/auth.model';
import { AuthService } from '@core/services/auth.service';
import { authInterceptor } from './auth.interceptor';

const REFRESHED_AUTH: AuthResponse = {
  accessToken: 'new-jwt-token',
  tokenType: 'Bearer',
  expiresInSeconds: 900,
  user: {
    id: 'user-1',
    email: 'ana@empresa.com',
    fullName: 'Ana García',
    roles: ['ROLE_USER'],
    createdAt: '2026-12-15T12:00:00Z',
  },
};

describe('authInterceptor', () => {
  let http: HttpClient;
  let httpMock: HttpTestingController;
  let authService: AuthService;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpClient);
    httpMock = TestBed.inject(HttpTestingController);
    authService = TestBed.inject(AuthService);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('refreshes token once on 401 and retries protected request', () => {
    authService.login({ email: 'ana@empresa.com', password: 'Password1' }).subscribe();
    httpMock
      .expectOne('/api/auth/login')
      .flush({ ...REFRESHED_AUTH, accessToken: 'expired-token' });

    let responseData: unknown = null;
    http.get('/api/monitors').subscribe((res) => {
      responseData = res;
    });

    const firstAttempt = httpMock.expectOne('/api/monitors');
    expect(firstAttempt.request.headers.get('Authorization')).toBe('Bearer expired-token');
    firstAttempt.flush({ status: 401 }, { status: 401, statusText: 'Unauthorized' });

    const refreshReq = httpMock.expectOne('/api/auth/refresh');
    refreshReq.flush(REFRESHED_AUTH);

    const retryAttempt = httpMock.expectOne('/api/monitors');
    expect(retryAttempt.request.headers.get('Authorization')).toBe('Bearer new-jwt-token');
    retryAttempt.flush([]);

    expect(responseData).toEqual([]);
  });
});
