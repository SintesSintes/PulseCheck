import { HttpErrorResponse } from '@angular/common/http';
import { type FormGroup } from '@angular/forms';
import { type NormalizedApiError } from '@core/models/api-error.model';

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value);
}

function extractFieldErrors(rawErrors: unknown): Readonly<Record<string, string>> {
  if (!isRecord(rawErrors)) {
    return {};
  }

  const normalized: Record<string, string> = {};
  for (const [field, message] of Object.entries(rawErrors)) {
    if (typeof message === 'string' && message.trim().length > 0) {
      normalized[field] = message;
    }
  }
  return normalized;
}

export function normalizeHttpError(error: unknown): NormalizedApiError {
  if (error instanceof HttpErrorResponse) {
    if (error.status === 0) {
      return {
        status: 0,
        title: 'Error de conexión',
        message: 'No pudimos conectar con el servidor. Verificá tu conexión e intentá nuevamente.',
        fieldErrors: {},
        isNetworkError: true,
      };
    }

    const body: unknown = error.error;
    if (isRecord(body)) {
      const rawTitle = body['title'];
      const rawDetail = body['detail'];
      const rawStatus = body['status'];
      const title =
        typeof rawTitle === 'string' && rawTitle.trim() ? rawTitle : 'Error en la solicitud';
      const detail =
        typeof rawDetail === 'string' && rawDetail.trim()
          ? rawDetail
          : typeof error.message === 'string' && error.message.trim()
            ? error.message
            : 'Ocurrió un error inesperado al procesar la solicitud.';

      return {
        status: typeof rawStatus === 'number' ? rawStatus : error.status,
        title,
        message: detail,
        fieldErrors: extractFieldErrors(body['errors']),
        isNetworkError: false,
      };
    }

    return {
      status: error.status,
      title: 'Error en la solicitud',
      message:
        typeof body === 'string' && body.trim() ? body : 'No se pudo completar la operación.',
      fieldErrors: {},
      isNetworkError: false,
    };
  }

  if (isNormalizedApiError(error)) {
    return error;
  }

  return {
    status: 500,
    title: 'Error inesperado',
    message: 'Ocurrió un error inesperado. Intentá nuevamente.',
    fieldErrors: {},
    isNetworkError: false,
  };
}

export function isNormalizedApiError(value: unknown): value is NormalizedApiError {
  return (
    isRecord(value) &&
    typeof value['status'] === 'number' &&
    typeof value['message'] === 'string' &&
    isRecord(value['fieldErrors'])
  );
}

export function applyServerFieldErrors(
  form: FormGroup,
  fieldErrors: Readonly<Record<string, string>>,
): void {
  for (const [field, message] of Object.entries(fieldErrors)) {
    const control = form.get(field);
    if (control) {
      control.setErrors({ ...(control.errors ?? {}), serverError: message });
      control.markAsTouched();
    }
  }
}
