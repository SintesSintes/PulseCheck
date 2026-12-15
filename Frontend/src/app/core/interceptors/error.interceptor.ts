import { type HttpInterceptorFn } from '@angular/common/http';
import { normalizeHttpError } from '@core/utils/api-error.util';
import { catchError, throwError } from 'rxjs';

export const errorInterceptor: HttpInterceptorFn = (req, next) =>
  next(req).pipe(catchError((error: unknown) => throwError(() => normalizeHttpError(error))));
