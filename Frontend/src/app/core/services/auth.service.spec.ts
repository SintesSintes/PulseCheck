import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { type AuthResponse } from '@core/models/auth.model';
import { AuthService } from './auth.service';

const MOCK_AUTH_RESPONSE: AuthResponse = {
  accessToken: 'jwt-access-123',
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

describe('AuthService', () => {
  let service: AuthService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    service = TestBed.inject(AuthService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('stores access token and user in memory after login', () => {
    service.login({ email: 'ana@empresa.com', password: 'Password1' }).subscribe((res) => {
      expect(res.accessToken).toBe('jwt-access-123');
    });

    const req = httpMock.expectOne('/api/auth/login');
    expect(req.request.method).toBe('POST');
    expect(req.request.withCredentials).toBe(true);
    req.flush(MOCK_AUTH_RESPONSE);

    expect(service.isAuthenticated()).toBe(true);
    expect(service.getAccessToken()).toBe('jwt-access-123');
    expect(service.user()?.email).toBe('ana@empresa.com');
  });

  it('deduplicates concurrent refreshSession calls', () => {
    const tokens: Array<string | null> = [];
    service.refreshSession().subscribe((token) => tokens.push(token));
    service.refreshSession().subscribe((token) => tokens.push(token));

    const req = httpMock.expectOne('/api/auth/refresh');
    expect(req.request.withCredentials).toBe(true);
    req.flush(MOCK_AUTH_RESPONSE);

    expect(tokens).toEqual(['jwt-access-123', 'jwt-access-123']);
  });

  it('clears in-memory session on logout even if backend returns error', () => {
    service.login({ email: 'ana@empresa.com', password: 'Password1' }).subscribe();
    httpMock.expectOne('/api/auth/login').flush(MOCK_AUTH_RESPONSE);

    service.logout(false).subscribe();
    const logoutReq = httpMock.expectOne('/api/auth/logout');
    logoutReq.flush({}, { status: 500, statusText: 'Server Error' });

    expect(service.isAuthenticated()).toBe(false);
    expect(service.getAccessToken()).toBeNull();
    expect(service.user()).toBeNull();
  });
});
