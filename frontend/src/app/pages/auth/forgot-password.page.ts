import { ChangeDetectionStrategy, Component, ElementRef, OnInit, inject, input, signal, viewChild } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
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
import { ResendCodeComponent, digitsOnly } from './resend-code.component';

/**
 * Forgot password: username or email, then the emailed code and a new password. The server answers the
 * first step the same way whether or not the account exists, so the page never says either.
 */
@Component({
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, MatFormFieldModule, MatInputModule, MatButtonModule, MatIconModule, MatProgressSpinnerModule, AuthFrameComponent, ResendCodeComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <ll-auth-frame>
      @if (askedFor(); as who) {
        <h2>Set a new password</h2>
        <p class="sent-to">If <strong>{{ who }}</strong> has a LunchLedger account, we've sent a 6-digit code to its email.</p>
        @if (error()) { <div class="error" role="alert"><mat-icon>error</mat-icon><span>{{ error() }}</span></div> }
        <form [formGroup]="resetForm" (ngSubmit)="reset()">
          <input type="text" name="username" autocomplete="username" [value]="who" hidden>
          <mat-form-field class="code-input">
            <mat-label>Code from the email</mat-label>
            <input #codeInput matInput formControlName="code" inputmode="numeric" autocomplete="one-time-code"
                   maxlength="12" required (input)="onCodeInput()">
            @if (resetForm.controls.code.invalid) { <mat-error>Enter the 6-digit code from the email</mat-error> }
          </mat-form-field>
          <mat-form-field>
            <mat-label>New password</mat-label>
            <input matInput [type]="show() ? 'text' : 'password'" formControlName="newPassword" autocomplete="new-password" required>
            <button mat-icon-button matSuffix type="button" (click)="show.set(!show())" [attr.aria-label]="show() ? 'Hide password' : 'Show password'">
              <mat-icon>{{ show() ? 'visibility_off' : 'visibility' }}</mat-icon>
            </button>
            <mat-hint>You'll be signed out on your other devices</mat-hint>
            @if (resetForm.controls.newPassword.invalid) { <mat-error>At least 6 characters</mat-error> }
          </mat-form-field>
          <button mat-flat-button class="submit" type="submit" [disabled]="busy()">
            @if (busy()) { <mat-spinner diameter="20" /> } @else { Set password and sign in }
          </button>
        </form>
        <div class="code-actions">
          <ll-resend-code [availableAt]="resendAt()" [busy]="resending()" (resend)="resend()" />
          <button mat-button type="button" (click)="startOver()">Use a different username or email</button>
        </div>
        <p class="hint">No email? Check spam, and the username or email you entered. The code works for {{ validMinutes() }} minutes.</p>
      } @else {
        <h2>Forgot your password?</h2>
        <p class="sub">Enter your username or email. We'll email you a code to set a new one.</p>
        @if (error()) { <div class="error" role="alert"><mat-icon>error</mat-icon><span>{{ error() }}</span></div> }
        <form [formGroup]="askForm" (ngSubmit)="ask()">
          <mat-form-field>
            <mat-label>Username or email</mat-label>
            <input matInput formControlName="identifier" autocomplete="username" autocapitalize="none" required>
            @if (askForm.controls.identifier.hasError('required')) { <mat-error>Enter your username or email</mat-error> }
          </mat-form-field>
          <button mat-flat-button class="submit" type="submit" [disabled]="busy()">
            @if (busy()) { <mat-spinner diameter="20" /> } @else { Email me a code }
          </button>
        </form>
        <p class="alt">Remembered it? <a routerLink="/login">Sign in</a></p>
      }
    </ll-auth-frame>
  `,
  styleUrl: './auth-form.scss',
})
export class ForgotPasswordPage implements OnInit {
  private auth = inject(AuthService);
  private router = inject(Router);
  private toast = inject(Toast);
  private fb = inject(FormBuilder);
  /** Prefilled from the login page (?identifier=...). */
  readonly identifier = input<string | undefined>(undefined);

  protected askForm = this.fb.nonNullable.group({ identifier: ['', Validators.required] });
  protected resetForm = this.fb.nonNullable.group({
    code: ['', [Validators.required, Validators.pattern(/^\d{6}$/)]],
    newPassword: ['', [Validators.required, Validators.minLength(6)]],
  });
  private codeInput = viewChild<ElementRef<HTMLInputElement>>('codeInput');

  /** The username or email a code was asked for: the page shows the second step. */
  protected askedFor = signal<string | null>(null);
  protected resendAt = signal(0);
  protected validMinutes = signal(10);
  protected busy = signal(false);
  protected resending = signal(false);
  protected show = signal(false);
  protected error = signal<string | null>(null);

  ngOnInit(): void {
    const id = this.identifier()?.trim();
    if (id) this.askForm.controls.identifier.setValue(id);
  }

  ask(): void {
    if (this.askForm.invalid) { this.askForm.markAllAsTouched(); return; }
    const who = this.askForm.controls.identifier.value.trim();
    this.busy.set(true);
    this.error.set(null);
    this.auth.forgotPassword(who).subscribe({
      next: (sent) => {
        this.busy.set(false);
        this.askedFor.set(who);
        this.resetForm.reset();
        this.codeSent(sent);
      },
      error: (e) => { this.busy.set(false); this.error.set(errorMessage(e)); },
    });
  }

  protected onCodeInput(): void {
    const ctrl = this.resetForm.controls.code;
    const digits = digitsOnly(ctrl.value);
    if (digits !== ctrl.value) ctrl.setValue(digits);
  }

  reset(): void {
    const who = this.askedFor();
    if (!who) return;
    if (this.resetForm.invalid) { this.resetForm.markAllAsTouched(); return; }
    this.busy.set(true);
    this.error.set(null);
    const { code, newPassword } = this.resetForm.getRawValue();
    this.auth.resetPassword({ identifier: who, code, newPassword }).subscribe({
      next: () => {
        this.toast.ok('Password set. You\'re signed in.');
        this.router.navigateByUrl('/');
      },
      error: (e) => {
        this.busy.set(false);
        this.error.set(errorMessage(e));
        this.resetForm.controls.code.reset();
        this.focusCode();
      },
    });
  }

  resend(): void {
    const who = this.askedFor();
    if (!who) return;
    this.resending.set(true);
    this.error.set(null);
    this.auth.forgotPassword(who).subscribe({
      next: (sent) => {
        this.resending.set(false);
        this.codeSent(sent);
        this.toast.ok('If the account exists, a new code is on its way. Only the newest one works.');
      },
      error: (e) => { this.resending.set(false); this.error.set(errorMessage(e)); },
    });
  }

  startOver(): void {
    this.askedFor.set(null);
    this.error.set(null);
  }

  private codeSent(sent: CodeSent): void {
    this.resendAt.set(Date.now() + sent.resendInSeconds * 1000);
    this.validMinutes.set(Math.round(sent.expiresInSeconds / 60));
    this.focusCode();
  }

  private focusCode(): void {
    setTimeout(() => this.codeInput()?.nativeElement.focus());
  }
}
