export type UserRole = 'ROLE_USER' | 'ROLE_ADMIN';

export interface User {
  readonly id: string;
  readonly email: string;
  readonly fullName: string;
  readonly roles: readonly UserRole[];
  readonly createdAt: string;
}

export interface LoginRequest {
  readonly email: string;
  readonly password: string;
}

export interface RegisterRequest {
  readonly email: string;
  readonly password: string;
  readonly fullName: string;
}

export interface ForgotPasswordRequest {
  readonly email: string;
}

export interface ResetPasswordRequest {
  readonly token: string;
  readonly newPassword: string;
}

export interface AuthResponse {
  readonly accessToken: string;
  readonly tokenType: string;
  readonly expiresInSeconds: number;
  readonly user: User;
}

export interface MessageResponse {
  readonly message: string;
}
