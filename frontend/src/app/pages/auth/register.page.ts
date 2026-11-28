import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { HttpErrorResponse } from '@angular/common/http';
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
      <h2>Start your khata</h2>
      <p class="sub">It takes a minute. Your colleagues don't need an account.</p>
      @if (error()) { <div class="error" role="alert"><mat-icon>error</mat-icon><span>{{ error() }}</span></div> }
      <form [formGroup]="form" (ngSubmit)="submit()">
        <mat-form-field>
          <mat-label>Your name</mat-label>
          <input matInput formControlName="fullName" autocomplete="name" required>
          @if (form.controls.fullName.hasError('required')) { <mat-error>Tell us your name</mat-error> }
        </mat-form-field>
        <mat-form-field>
          <mat-label>Username</mat-label>
          <input matInput formControlName="username" autocomplete="username" autocapitalize="none" required>
          <mat-hint>Friends can find you by this</mat-hint>
          @if (form.controls.username.hasError('pattern') || form.controls.username.hasError('required')) {
            <mat-error>3–40 letters, numbers, dot, dash or underscore</mat-error>
          }
          @if (form.controls.username.hasError('server')) { <mat-error>{{ form.controls.username.getError('server') }}</mat-error> }
        </mat-form-field>
        <mat-form-field>
          <mat-label>Email</mat-label>
          <input matInput type="email" formControlName="email" autocomplete="email" required>
          @if (form.controls.email.invalid) { <mat-error>{{ form.controls.email.getError('server') || 'Enter a valid email' }}</mat-error> }
        </mat-form-field>
        <mat-form-field>
          <mat-label>Password</mat-label>
          <input matInput type="password" formControlName="password" autocomplete="new-password" required>
          @if (form.controls.password.invalid) { <mat-error>At least 6 characters</mat-error> }
        </mat-form-field>
        <button mat-flat-button class="submit" type="submit" [disabled]="busy()">
          @if (busy()) { <mat-spinner diameter="20" /> } @else { Create account }
        </button>
      </form>
      <ll-oauth-buttons />
      <p class="alt">Already have an account? <a routerLink="/login">Sign in</a></p>
    </ll-auth-frame>
  `,
  styleUrl: './auth-form.scss',
})
export class RegisterPage {
  private auth = inject(AuthService);
  private router = inject(Router);
  protected form = inject(FormBuilder).nonNullable.group({
    fullName: ['', Validators.required],
    username: ['', [Validators.required, Validators.pattern(/^[a-zA-Z0-9._-]{3,40}$/)]],
    email: ['', [Validators.required, Validators.email]],
    password: ['', [Validators.required, Validators.minLength(6)]],
  });
  protected busy = signal(false);
  protected error = signal<string | null>(null);

  submit(): void {
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    this.busy.set(true);
    this.error.set(null);
    this.auth.register(this.form.getRawValue()).subscribe({
      next: () => this.router.navigateByUrl('/'),
      error: (e) => {
        this.busy.set(false);
        const msg = errorMessage(e);
        if (e instanceof HttpErrorResponse && e.status === 409) {
          const ctrl = msg.toLowerCase().includes('email') ? this.form.controls.email : this.form.controls.username;
          ctrl.setErrors({ server: msg });
          ctrl.markAsTouched();
        } else {
          this.error.set(msg);
        }
      },
    });
  }
}
