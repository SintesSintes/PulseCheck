import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { errorInterceptor } from '@core/interceptors/error.interceptor';
import { RegisterPageComponent } from './register-page.component';

describe('RegisterPageComponent', () => {
  let httpMock: HttpTestingController;
  let router: Router;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [RegisterPageComponent],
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

  it('rejects weak passwords without uppercase and digit', () => {
    const fixture = TestBed.createComponent(RegisterPageComponent);
    fixture.detectChanges();
    const host = fixture.nativeElement as HTMLElement;

    const nameInput = host.querySelector('#register-full-name') as HTMLInputElement;
    const emailInput = host.querySelector('#register-email') as HTMLInputElement;
    const passInput = host.querySelector('#register-password') as HTMLInputElement;

    nameInput.value = 'Ana García';
    nameInput.dispatchEvent(new Event('input'));
    emailInput.value = 'ana@empresa.com';
    emailInput.dispatchEvent(new Event('input'));
    passInput.value = 'weakpassword';
    passInput.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    const submitButton = host.querySelector('button[type="submit"]') as HTMLButtonElement;
    submitButton.click();
    fixture.detectChanges();

    expect(host.textContent).toContain(
      'Debe incluir al menos una mayúscula, una minúscula y un número.',
    );
    httpMock.expectNone('/api/auth/register');
  });

  it('shows 409 conflict message when email is already registered', () => {
    vi.spyOn(router, 'navigate').mockResolvedValue(true);
    const fixture = TestBed.createComponent(RegisterPageComponent);
    fixture.detectChanges();
    const host = fixture.nativeElement as HTMLElement;

    const nameInput = host.querySelector('#register-full-name') as HTMLInputElement;
    const emailInput = host.querySelector('#register-email') as HTMLInputElement;
    const passInput = host.querySelector('#register-password') as HTMLInputElement;

    nameInput.value = 'Ana García';
    nameInput.dispatchEvent(new Event('input'));
    emailInput.value = 'ana@empresa.com';
    emailInput.dispatchEvent(new Event('input'));
    passInput.value = 'StrongPass1';
    passInput.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    const submitButton = host.querySelector('button[type="submit"]') as HTMLButtonElement;
    submitButton.click();

    const req = httpMock.expectOne('/api/auth/register');
    req.flush(
      {
        status: 409,
        title: 'Correo ya registrado',
        detail: 'El correo ya se encuentra registrado',
      },
      { status: 409, statusText: 'Conflict' },
    );
    fixture.detectChanges();

    expect(host.textContent).toContain('El correo ya se encuentra registrado');
  });
});
