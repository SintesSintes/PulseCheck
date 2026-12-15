import { type AbstractControl, type ValidationErrors, type ValidatorFn } from '@angular/forms';

const PASSWORD_COMPLEXITY_REGEX = /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d).+$/;

export function httpUrlValidator(): ValidatorFn {
  return (control: AbstractControl): ValidationErrors | null => {
    const rawValue: unknown = control.value;
    if (typeof rawValue !== 'string' || rawValue.trim().length === 0) {
      return null;
    }

    const trimmed = rawValue.trim();
    if (trimmed.length > 2048) {
      return { urlMaxLength: true };
    }

    try {
      const parsed = new URL(trimmed);
      if (parsed.protocol !== 'http:' && parsed.protocol !== 'https:') {
        return { invalidUrlProtocol: true };
      }
      if (!parsed.hostname) {
        return { invalidUrl: true };
      }
      return null;
    } catch {
      return { invalidUrl: true };
    }
  };
}

export function timingsCrossValidator(
  intervalControlName = 'intervalSeconds',
  timeoutControlName = 'timeoutMs',
): ValidatorFn {
  return (group: AbstractControl): ValidationErrors | null => {
    const intervalControl = group.get(intervalControlName);
    const timeoutControl = group.get(timeoutControlName);
    if (!intervalControl || !timeoutControl) {
      return null;
    }

    const intervalSeconds = Number(intervalControl.value);
    const timeoutMs = Number(timeoutControl.value);
    if (!Number.isFinite(intervalSeconds) || !Number.isFinite(timeoutMs)) {
      return null;
    }

    if (timeoutMs >= intervalSeconds * 1000) {
      return { timeoutExceedsInterval: true };
    }

    return null;
  };
}

export function strongPasswordValidator(): ValidatorFn {
  return (control: AbstractControl): ValidationErrors | null => {
    const value: unknown = control.value;
    if (typeof value !== 'string' || value.length === 0) {
      return null;
    }

    if (!PASSWORD_COMPLEXITY_REGEX.test(value)) {
      return { weakPassword: true };
    }

    return null;
  };
}

export function passwordStrengthScore(password: string): 0 | 1 | 2 | 3 {
  if (!password) {
    return 0;
  }

  let checks = 0;
  if (password.length >= 8) checks++;
  if (/[a-z]/.test(password) && /[A-Z]/.test(password)) checks++;
  if (/\d/.test(password)) checks++;

  if (checks === 0) return 0;
  if (checks === 1) return 1;
  if (checks === 2) return 2;
  return 3;
}
