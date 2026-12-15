import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { errorInterceptor } from '@core/interceptors/error.interceptor';
import { LoginPageComponent } from './login-page.component';

describe('LoginPageComponent', () => {
  let httpMock: HttpTestingController;
  let router: Router;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [LoginPageComponent],
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([errorInterceptor])),
        provideHttpClientTesting(),
      ],
    }).compileComponents();

    httpMock = TestBed.inject(HttpTestingController);
    router = TestBed.inject(Router);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('renders validation errors when submitted empty', () => {
    const fixture = TestBed.createComponent(LoginPageComponent);
    fixture.detectChanges();
    const host = fixture.nativeElement as HTMLElement;

    const submitButton = host.querySelector('button[type="submit"]') as HTMLButtonElement;
    submitButton.click();
    fixture.detectChanges();

    const text = host.textContent ?? '';
    expect(text).toContain('El correo electrónico es obligatorio.');
    expect(text).toContain('La contraseña es obligatoria.');
  });

  it('displays ProblemDetail error on 401 and navigates on success', () => {
    const navigateSpy = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
    const fixture = TestBed.createComponent(LoginPageComponent);
    fixture.detectChanges();
    const host = fixture.nativeElement as HTMLElement;

    const emailInput = host.querySelector('#login-email') as HTMLInputElement;
    const passInput = host.querySelector('#login-password') as HTMLInputElement;
    emailInput.value = 'ana@empresa.com';
    emailInput.dispatchEvent(new Event('input'));
    passInput.value = 'WrongPass1';
    passInput.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    const submitButton = host.querySelector('button[type="submit"]') as HTMLButtonElement;
    submitButton.click();
    fixture.detectChanges();

    const failedReq = httpMock.expectOne('/api/auth/login');
    failedReq.flush(
      { status: 401, title: 'No autorizado', detail: 'Credenciales inválidas' },
      { status: 401, statusText: 'Unauthorized' },
    );
    fixture.detectChanges();

    expect(host.textContent).toContain('Credenciales inválidas');

    submitButton.click();
    const okReq = httpMock.expectOne('/api/auth/login');
    okReq.flush({
      accessToken: 'jwt-ok',
      tokenType: 'Bearer',
      expiresInSeconds: 900,
      user: {
        id: 'u1',
        email: 'ana@empresa.com',
        fullName: 'Ana García',
        roles: ['ROLE_USER'],
        createdAt: '2026-12-15T12:00:00Z',
      },
    });

    expect(navigateSpy).toHaveBeenCalledWith('/monitors');
  });
});
