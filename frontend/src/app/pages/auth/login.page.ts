import { ChangeDetectionStrategy, Component, inject, input, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { Router, RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth.service';
import { errorMessage } from '../../core/format';
import { AuthFrameComponent } from './auth-frame.component';
import { OAuthButtonsComponent } from './oauth-buttons.component';

@Component({
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, MatFormFieldModule, MatInputModule, MatButtonModule, MatIconModule, MatProgressSpinnerModule, AuthFrameComponent, OAuthButtonsComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <ll-auth-frame>
      <h2>Welcome back</h2>
      <p class="sub">Sign in to open your khata.</p>
      @if (error() || oauthError()) {
        <div class="error" role="alert"><mat-icon>error</mat-icon><span>{{ error() || oauthError() }}</span></div>
      }
      <form [formGroup]="form" (ngSubmit)="submit()">
        <mat-form-field>
          <mat-label>Username or email</mat-label>
          <input matInput formControlName="identifier" autocomplete="username" autocapitalize="none" required>
          @if (form.controls.identifier.hasError('required')) { <mat-error>Enter your username or email</mat-error> }
        </mat-form-field>
        <mat-form-field>
          <mat-label>Password</mat-label>
          <input matInput [type]="show() ? 'text' : 'password'" formControlName="password" autocomplete="current-password" required>
          <button mat-icon-button matSuffix type="button" (click)="show.set(!show())" [attr.aria-label]="show() ? 'Hide password' : 'Show password'">
            <mat-icon>{{ show() ? 'visibility_off' : 'visibility' }}</mat-icon>
          </button>
          @if (form.controls.password.hasError('required')) { <mat-error>Enter your password</mat-error> }
        </mat-form-field>
        <div class="forgot">
          <a routerLink="/forgot-password" [queryParams]="{ identifier: form.controls.identifier.value.trim() || null }">Forgot password?</a>
        </div>
        <button mat-flat-button class="submit" type="submit" [disabled]="busy()">
          @if (busy()) { <mat-spinner diameter="20" /> } @else { Sign in }
        </button>
      </form>
      <ll-oauth-buttons />
      <p class="alt">New here? <a routerLink="/register">Create an account</a></p>
    </ll-auth-frame>
  `,
  styleUrl: './auth-form.scss',
})
export class LoginPage {
  private auth = inject(AuthService);
  private router = inject(Router);
  readonly oauthError = input<string | undefined>(undefined);

  protected form = inject(FormBuilder).nonNullable.group({
    identifier: ['', Validators.required],
    password: ['', Validators.required],
  });
  protected busy = signal(false);
  protected show = signal(false);
  protected error = signal<string | null>(null);

  submit(): void {
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    this.busy.set(true);
    this.error.set(null);
    const { identifier, password } = this.form.getRawValue();
    this.auth.login(identifier, password).subscribe({
      next: () => this.router.navigateByUrl('/'),
      error: (e) => { this.busy.set(false); this.error.set(errorMessage(e)); },
    });
  }
}
