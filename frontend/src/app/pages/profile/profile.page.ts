import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatSlideToggleModule } from '@angular/material/slide-toggle';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../core/auth.service';
import { errorMessage } from '../../core/format';
import { ThemeService } from '../../core/theme.service';
import { Toast } from '../../core/toast.service';
import { AvatarComponent } from '../../shared/avatar.component';

@Component({
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, MatButtonModule, MatFormFieldModule, MatIconModule, MatInputModule, MatSlideToggleModule, AvatarComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page narrow">
      @if (auth.user(); as u) {
        <header class="page-head">
          <div class="id">
            <ll-avatar [name]="u.fullName" [id]="u.id" [src]="u.avatarUrl" [size]="56" />
            <div><h1>{{ u.fullName }}</h1><p class="sub">&#64;{{ u.username }} · {{ u.email }}</p></div>
          </div>
        </header>

        <section class="sheet">
          <div class="sheet-head"><h2>Profile</h2></div>
          <form class="sheet-body f" [formGroup]="profile" (ngSubmit)="saveProfile()">
            <mat-form-field><mat-label>Name</mat-label><input matInput formControlName="fullName" required maxlength="120"></mat-form-field>
            <mat-form-field>
              <mat-label>Username</mat-label><input matInput formControlName="username" required autocapitalize="none">
              <mat-hint>Friends find you by this</mat-hint>
              @if (profile.controls.username.invalid) { <mat-error>3–40 letters, numbers, dot, dash or underscore</mat-error> }
            </mat-form-field>
            <div class="row"><button mat-flat-button type="submit" [disabled]="profile.pristine">Save profile</button></div>
          </form>
        </section>

        <section class="sheet">
          <div class="sheet-head"><h2>{{ u.hasPassword ? 'Change password' : 'Set a password' }}</h2></div>
          <form class="sheet-body f" [formGroup]="pw" (ngSubmit)="savePassword(u.hasPassword)">
            @if (!u.hasPassword) { <p class="muted small full">You sign in with {{ providers(u.linkedProviders) }}. Set a password to also sign in with your username.</p> }
            @if (u.hasPassword) {
              <mat-form-field><mat-label>Current password</mat-label><input matInput type="password" formControlName="currentPassword" autocomplete="current-password"></mat-form-field>
            }
            <mat-form-field>
              <mat-label>New password</mat-label><input matInput type="password" formControlName="newPassword" autocomplete="new-password">
              @if (pw.controls.newPassword.invalid) { <mat-error>At least 6 characters</mat-error> }
            </mat-form-field>
            <div class="row"><button mat-stroked-button type="submit" [disabled]="!pw.controls.newPassword.value">Update password</button></div>
          </form>
        </section>

        <section class="sheet">
          <div class="sheet-head"><h2>Getting paid</h2><a mat-button routerLink="/settings/payments">Payment settings</a></div>
          <p class="sheet-body muted">Add your payment QR codes, and let LunchLedger record payments from your bank's email alerts.</p>
        </section>

        <section class="sheet">
          <div class="sheet-head"><h2>Preferences</h2></div>
          <div class="sheet-body prefs">
            <mat-slide-toggle [checked]="theme.dark()" (change)="theme.toggle()">Dark theme</mat-slide-toggle>
            <div class="pref">
              <mat-slide-toggle [checked]="u.activityEmails" [disabled]="savingEmails()" (change)="setActivityEmails($event.checked)">Activity emails</mat-slide-toggle>
              <p class="muted small">Email me at {{ u.email }} when a friend records a lunch, payment or handover that involves me, with what I owe them now.</p>
            </div>
            <p class="muted small">Sign-in methods: {{ providers(u.linkedProviders, u.hasPassword) }}</p>
          </div>
        </section>
      }
    </div>
  `,
  styles: `
    .narrow { max-width: 760px; }
    .id { display: flex; gap: 16px; align-items: center; }
    .sheet + .sheet { margin-top: 16px; }
    .f { display: grid; grid-template-columns: 1fr 1fr; gap: 4px 16px; }
    .full, .row { grid-column: 1 / -1; }
    .row { display: flex; justify-content: flex-end; }
    .prefs { display: grid; gap: 10px; }
    .pref p { margin: 2px 0 0 52px; }
    @media (max-width: 600px) { .f { grid-template-columns: 1fr; } }
  `,
})
export class ProfilePage {
  protected auth = inject(AuthService);
  protected theme = inject(ThemeService);
  private toast = inject(Toast);
  private fb = inject(FormBuilder);
  protected profile = this.fb.nonNullable.group({
    fullName: [this.auth.user()?.fullName ?? '', Validators.required],
    username: [this.auth.user()?.username ?? '', [Validators.required, Validators.pattern(/^[a-zA-Z0-9._-]{3,40}$/)]],
  });
  protected pw = this.fb.nonNullable.group({ currentPassword: [''], newPassword: ['', Validators.minLength(6)] });
  protected busy = signal(false);
  protected savingEmails = signal(false);

  setActivityEmails(on: boolean): void {
    this.savingEmails.set(true);
    this.auth.updateEmailPreferences({ activityEmails: on }).subscribe({
      next: () => { this.savingEmails.set(false); this.toast.ok(on ? 'Activity emails are on.' : 'Activity emails are off.'); },
      error: (e) => { this.savingEmails.set(false); this.toast.error(e); },
    });
  }

  saveProfile(): void {
    if (this.profile.invalid) return;
    this.auth.updateProfile(this.profile.getRawValue()).subscribe({
      next: () => { this.profile.markAsPristine(); this.toast.ok('Profile saved.'); },
      error: (e) => this.toast.error(e),
    });
  }

  savePassword(hasPassword: boolean): void {
    if (this.pw.invalid) return;
    const v = this.pw.getRawValue();
    this.auth.changePassword({ currentPassword: hasPassword ? v.currentPassword : undefined, newPassword: v.newPassword }).subscribe({
      next: () => {
        this.pw.reset();
        this.toast.ok(`${hasPassword ? 'Password updated' : 'Password set'}. Other devices have been signed out.`);
      },
      error: (e) => this.toast.ok(errorMessage(e)),
    });
  }

  protected providers(list: string[], password = false): string {
    const names = list.map((p) => (p === 'google' ? 'Google' : p === 'github' ? 'GitHub' : p));
    if (password) names.unshift('Username & password');
    return names.length ? names.join(', ') : 'Username & password';
  }
}
