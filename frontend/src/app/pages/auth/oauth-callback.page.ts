import { ChangeDetectionStrategy, Component, OnInit, inject } from '@angular/core';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { Router } from '@angular/router';
import { AuthService } from '../../core/auth.service';

/** The backend redirects here with #token=… after Google/GitHub sign-in. */
@Component({
  standalone: true,
  imports: [MatProgressSpinnerModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `<div class="wait"><mat-spinner diameter="36" /><p>Opening your khata…</p></div>`,
  styles: `.wait { min-height: 100vh; display: grid; place-content: center; justify-items: center; gap: 16px; color: var(--ink-2); }`,
})
export class OAuthCallbackPage implements OnInit {
  private auth = inject(AuthService);
  private router = inject(Router);

  async ngOnInit(): Promise<void> {
    const token = new URLSearchParams(location.hash.replace(/^#/, '')).get('token');
    history.replaceState(null, '', location.pathname);
    if (!token) {
      this.router.navigate(['/login'], { queryParams: { oauthError: 'Sign-in didn’t finish. Please try again.' } });
      return;
    }
    try {
      await this.auth.acceptToken(token);
      this.router.navigateByUrl('/');
    } catch {
      this.auth.logout(false);
      this.router.navigate(['/login'], { queryParams: { oauthError: 'Sign-in didn’t finish. Please try again.' } });
    }
  }
}
