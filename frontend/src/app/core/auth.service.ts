import { HttpClient } from '@angular/common/http';
import { isPlatformBrowser } from '@angular/common';
import { Injectable, PLATFORM_ID, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, firstValueFrom, map, tap } from 'rxjs';
import { AuthResponse, CodeSent, Me } from './models';

const TOKEN_KEY = 'll.token';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private http = inject(HttpClient);
  private router = inject(Router);
  /** False while pre-rendering at build time, where there is no localStorage and nobody is signed in. */
  private browser = isPlatformBrowser(inject(PLATFORM_ID));

  readonly user = signal<Me | null>(null);
  readonly signedIn = computed(() => this.user() !== null);

  get token(): string | null {
    return this.browser ? localStorage.getItem(TOKEN_KEY) : null;
  }

  /** Called once at startup: restore the session if the stored token still works. */
  async restore(): Promise<void> {
    if (!this.token) return;
    try {
      this.user.set(await firstValueFrom(this.http.get<Me>('/api/auth/me')));
    } catch {
      localStorage.removeItem(TOKEN_KEY);
    }
  }

  login(identifier: string, password: string): Observable<Me> {
    return this.http.post<AuthResponse>('/api/auth/login', { identifier, password }).pipe(tap((r) => this.accept(r)), map((r) => r.user));
  }

  /** Sign-up step 1: emails a code. The account only exists once {@link verifyRegistration} succeeds. */
  register(body: { username: string; email: string; fullName: string; password: string }): Observable<CodeSent> {
    return this.http.post<CodeSent>('/api/auth/register', body);
  }

  resendRegistrationCode(email: string): Observable<CodeSent> {
    return this.http.post<CodeSent>('/api/auth/register/resend', { email });
  }

  /** Sign-up step 2: creates the account and signs in. */
  verifyRegistration(email: string, code: string): Observable<Me> {
    return this.http.post<AuthResponse>('/api/auth/register/verify', { email, code }).pipe(tap((r) => this.accept(r)), map((r) => r.user));
  }

  /** Emails a reset code if the account exists; the answer is the same either way. */
  forgotPassword(identifier: string): Observable<CodeSent> {
    return this.http.post<CodeSent>('/api/auth/password/forgot', { identifier });
  }

  /** Sets the new password (other devices are signed out) and signs in here. */
  resetPassword(body: { identifier: string; code: string; newPassword: string }): Observable<Me> {
    return this.http.post<AuthResponse>('/api/auth/password/reset', body).pipe(tap((r) => this.accept(r)), map((r) => r.user));
  }

  /** OAuth callback hands us a bare token. */
  async acceptToken(token: string): Promise<void> {
    localStorage.setItem(TOKEN_KEY, token);
    this.user.set(await firstValueFrom(this.http.get<Me>('/api/auth/me')));
  }

  providers(): Observable<string[]> {
    return this.http.get<{ providers: string[] }>('/api/auth/providers').pipe(map((r) => r.providers));
  }

  updateProfile(body: { username: string; fullName: string }): Observable<Me> {
    return this.http.put<Me>('/api/auth/me', body).pipe(tap((u) => this.user.set(u)));
  }

  /** Other devices are signed out; this one gets a fresh token. */
  updateEmailPreferences(body: { activityEmails: boolean }): Observable<Me> {
    return this.http.put<Me>('/api/auth/me/emails', body).pipe(tap((u) => this.user.set(u)));
  }

  changePassword(body: { currentPassword?: string; newPassword: string }): Observable<Me> {
    return this.http.post<AuthResponse>('/api/auth/me/password', body).pipe(tap((r) => this.accept(r)), map((r) => r.user));
  }

  logout(redirect = true): void {
    localStorage.removeItem(TOKEN_KEY);
    this.user.set(null);
    if (redirect) this.router.navigateByUrl('/login');
  }

  private accept(r: AuthResponse): void {
    localStorage.setItem(TOKEN_KEY, r.token);
    this.user.set(r.user);
  }
}
