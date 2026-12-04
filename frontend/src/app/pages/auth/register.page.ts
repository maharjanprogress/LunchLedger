import { ChangeDetectionStrategy, Component, ElementRef, inject, signal, viewChild } from '@angular/core';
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
import { CodeSent } from '../../core/models';
import { Toast } from '../../core/toast.service';
import { AuthFrameComponent } from './auth-frame.component';
import { OAuthButtonsComponent } from './oauth-buttons.component';
import { ResendCodeComponent, digitsOnly } from './resend-code.component';

/** Sign-up in two steps: the details, then the code emailed to the address. The account is created at step 2. */
@Component({
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, MatFormFieldModule, MatInputModule, MatButtonModule, MatIconModule, MatProgressSpinnerModule, AuthFrameComponent, OAuthButtonsComponent, ResendCodeComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <ll-auth-frame>
      @if (sentTo(); as email) {
        <h2>Check your email</h2>
        <p class="sent-to">We sent a 6-digit code to <strong>{{ email }}</strong>. Enter it to finish creating your account.</p>
        @if (error()) { <div class="error" role="alert"><mat-icon>error</mat-icon><span>{{ error() }}</span></div> }
        <form [formGroup]="codeForm" (ngSubmit)="verify()">
          <mat-form-field class="code-input">
            <mat-label>Verification code</mat-label>
            <input #codeInput matInput formControlName="code" inputmode="numeric" autocomplete="one-time-code"
                   maxlength="12" required (input)="onCodeInput()">
            @if (codeForm.controls.code.invalid) { <mat-error>Enter the 6-digit code from the email</mat-error> }
          </mat-form-field>
          <button mat-flat-button class="submit" type="submit" [disabled]="busy()">
            @if (busy()) { <mat-spinner diameter="20" /> } @else { Verify and create account }
          </button>
        </form>
        <div class="code-actions">
          <ll-resend-code [availableAt]="resendAt()" [busy]="resending()" (resend)="resend()" />
          <button mat-button type="button" (click)="editDetails()">Change details</button>
        </div>
        <p class="hint">Can't find it? Check spam, or make sure the address is right. The code works for {{ validMinutes() }} minutes.</p>
      } @else {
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
            <mat-hint>We'll send a code to confirm it</mat-hint>
            @if (form.controls.email.invalid) { <mat-error>{{ form.controls.email.getError('server') || 'Enter a valid email' }}</mat-error> }
          </mat-form-field>
          <mat-form-field>
            <mat-label>Password</mat-label>
            <input matInput type="password" formControlName="password" autocomplete="new-password" required>
            @if (form.controls.password.invalid) { <mat-error>At least 6 characters</mat-error> }
          </mat-form-field>
          <button mat-flat-button class="submit" type="submit" [disabled]="busy()">
            @if (busy()) { <mat-spinner diameter="20" /> } @else { Continue }
          </button>
        </form>
        <ll-oauth-buttons />
        <p class="alt">Already have an account? <a routerLink="/login">Sign in</a></p>
      }
    </ll-auth-frame>
  `,
  styleUrl: './auth-form.scss',
})
export class RegisterPage {
  private auth = inject(AuthService);
  private router = inject(Router);
  private toast = inject(Toast);
  private fb = inject(FormBuilder);
  protected form = this.fb.nonNullable.group({
    fullName: ['', Validators.required],
    username: ['', [Validators.required, Validators.pattern(/^[a-zA-Z0-9._-]{3,40}$/)]],
    email: ['', [Validators.required, Validators.email]],
    password: ['', [Validators.required, Validators.minLength(6)]],
  });
  protected codeForm = this.fb.nonNullable.group({
    code: ['', [Validators.required, Validators.pattern(/^\d{6}$/)]],
  });
  private codeInput = viewChild<ElementRef<HTMLInputElement>>('codeInput');

  /** Set once a code has been sent: the page shows the code step. */
  protected sentTo = signal<string | null>(null);
  protected resendAt = signal(0);
  protected validMinutes = signal(10);
  protected busy = signal(false);
  protected resending = signal(false);
  protected error = signal<string | null>(null);

  submit(): void {
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    this.busy.set(true);
    this.error.set(null);
    this.auth.register(this.form.getRawValue()).subscribe({
      next: (sent) => { this.busy.set(false); this.codeSent(sent); },
      error: (e) => { this.busy.set(false); this.showFormError(e); },
    });
  }

  protected onCodeInput(): void {
    const ctrl = this.codeForm.controls.code;
    const digits = digitsOnly(ctrl.value);
    if (digits !== ctrl.value) ctrl.setValue(digits);
    // A full code (typed, pasted or autofilled) is sent right away.
    if (digits.length === 6 && !this.busy()) this.verify();
  }

  verify(): void {
    const email = this.sentTo();
    if (!email) return;
    if (this.codeForm.invalid) { this.codeForm.markAllAsTouched(); return; }
    this.busy.set(true);
    this.error.set(null);
    this.auth.verifyRegistration(email, this.codeForm.controls.code.value).subscribe({
      next: () => this.router.navigateByUrl('/'),
      error: (e) => {
        this.busy.set(false);
        if (e instanceof HttpErrorResponse && e.status === 409) {
          // The username or email was taken while the code was on its way: back to the details.
          this.sentTo.set(null);
          this.showFormError(e);
          return;
        }
        this.error.set(errorMessage(e));
        this.codeForm.reset();
        this.focusCode();
      },
    });
  }

  resend(): void {
    const email = this.sentTo();
    if (!email) return;
    this.resending.set(true);
    this.error.set(null);
    this.auth.resendRegistrationCode(email).subscribe({
      next: (sent) => {
        this.resending.set(false);
        this.codeSent(sent);
        this.toast.ok('We sent a new code. Only the newest one works.');
      },
      error: (e) => {
        this.resending.set(false);
        if (e instanceof HttpErrorResponse && (e.status === 400 || e.status === 409)) {
          this.sentTo.set(null);
          this.showFormError(e);
        } else {
          this.error.set(errorMessage(e));
        }
      },
    });
  }

  editDetails(): void {
    this.sentTo.set(null);
    this.error.set(null);
  }

  private codeSent(sent: CodeSent): void {
    this.sentTo.set(sent.email ?? this.form.controls.email.value.trim());
    this.resendAt.set(Date.now() + sent.resendInSeconds * 1000);
    this.validMinutes.set(Math.round(sent.expiresInSeconds / 60));
    this.codeForm.reset();
    this.focusCode();
  }

  private focusCode(): void {
    setTimeout(() => this.codeInput()?.nativeElement.focus());
  }

  private showFormError(e: unknown): void {
    const msg = errorMessage(e);
    if (e instanceof HttpErrorResponse && e.status === 409) {
      const ctrl = msg.toLowerCase().includes('email') ? this.form.controls.email : this.form.controls.username;
      ctrl.setErrors({ server: msg });
      ctrl.markAsTouched();
    } else {
      this.error.set(msg);
    }
  }
}
