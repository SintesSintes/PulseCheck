import { type ComponentFixture, TestBed } from '@angular/core/testing';
import { type NormalizedApiError } from '@core/models/api-error.model';
import { type CreateMonitorRequest } from '@core/models/monitor.model';
import { MonitorFormModalComponent } from './monitor-form-modal.component';

describe('MonitorFormModalComponent', () => {
  let fixture: ComponentFixture<MonitorFormModalComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [MonitorFormModalComponent],
    }).compileComponents();

    fixture = TestBed.createComponent(MonitorFormModalComponent);
    fixture.detectChanges();
  });

  it('validates required fields, http/https URL, and cross timing rules before emitting', () => {
    const submittedSpy = vi.fn();
    fixture.componentInstance.submitted.subscribe(submittedSpy);
    const host = fixture.nativeElement as HTMLElement;

    const nameInput = host.querySelector('#monitor-name') as HTMLInputElement;
    const urlInput = host.querySelector('#monitor-url') as HTMLInputElement;
    const intervalInput = host.querySelector('#monitor-interval') as HTMLInputElement;
    const timeoutInput = host.querySelector('#monitor-timeout') as HTMLInputElement;

    nameInput.value = 'API Test';
    nameInput.dispatchEvent(new Event('input'));
    urlInput.value = 'ftp://invalid.example.com';
    urlInput.dispatchEvent(new Event('input'));
    intervalInput.value = '10';
    intervalInput.dispatchEvent(new Event('input'));
    timeoutInput.value = '15000';
    timeoutInput.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    const submitButton = host.querySelector('button[type="submit"]') as HTMLButtonElement;
    submitButton.click();
    fixture.detectChanges();

    expect(submittedSpy).not.toHaveBeenCalled();
    expect(host.textContent).toContain('La URL debe comenzar con http:// o https://.');
    expect(host.textContent).toContain('El timeout en ms debe ser menor al intervalo de chequeo');

    urlInput.value = 'https://api.example.com/health';
    urlInput.dispatchEvent(new Event('input'));
    timeoutInput.value = '3000';
    timeoutInput.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    submitButton.click();

    const expected: CreateMonitorRequest = {
      name: 'API Test',
      url: 'https://api.example.com/health',
      intervalSeconds: 10,
      timeoutMs: 3000,
      expectedStatusCode: 200,
    };
    expect(submittedSpy).toHaveBeenCalledWith(expected);
  });

  it('renders backend 409/400 error banner without closing and disables submit while saving', () => {
    const apiError: NormalizedApiError = {
      status: 409,
      title: 'Recurso duplicado',
      message: 'Ya existe un monitor registrado para la URL',
      fieldErrors: { url: 'URL duplicada' },
      isNetworkError: false,
    };

    fixture.componentRef.setInput('apiError', apiError);
    fixture.componentRef.setInput('submitting', true);
    fixture.detectChanges();

    const host = fixture.nativeElement as HTMLElement;
    const submitButton = host.querySelector('button[type="submit"]') as HTMLButtonElement;

    expect(submitButton.disabled).toBe(true);
    expect(submitButton.textContent?.trim()).toBe('Guardando...');
    expect(host.textContent).toContain('Ya existe un monitor registrado para la URL');
  });
});
