export interface ProblemDetail {
  readonly type?: string;
  readonly title?: string;
  readonly status?: number;
  readonly detail?: string;
  readonly instance?: string;
  readonly timestamp?: string;
  readonly errors?: Readonly<Record<string, string>>;
}

export interface NormalizedApiError {
  readonly status: number;
  readonly title: string;
  readonly message: string;
  readonly fieldErrors: Readonly<Record<string, string>>;
  readonly isNetworkError: boolean;
}
