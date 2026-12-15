export interface AppEnvironment {
  readonly production: boolean;
  readonly apiBaseUrl: string;
}

export const environment: AppEnvironment = {
  production: true,
  apiBaseUrl: '/api',
};
