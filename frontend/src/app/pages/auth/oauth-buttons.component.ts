import { isPlatformBrowser } from '@angular/common';
import { ChangeDetectionStrategy, Component, PLATFORM_ID, inject, signal } from '@angular/core';
import { AuthService } from '../../core/auth.service';

/** Google/GitHub buttons; only providers with keys configured on the server are shown. */
@Component({
  selector: 'll-oauth-buttons',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (providers().length) {
      <div class="or"><span>or</span></div>
      <div class="btns">
        @if (providers().includes('google')) {
          <a class="oauth" href="/oauth2/authorization/google">
            <svg viewBox="0 0 24 24" width="18" height="18" aria-hidden="true"><path fill="#EA4335" d="M12 5.6c1.7 0 3.2.6 4.4 1.7l3.3-3.3C17.7 2.2 15 1.1 12 1.1 7.7 1.1 4 3.6 2.3 7.2l3.8 3c.9-2.7 3.1-4.6 5.9-4.6z"/><path fill="#4285F4" d="M21.4 12.2c0-.6-.1-1.1-.2-1.6H12v3.9h5.5c-.3 1.4-1.1 2.5-2.3 3.3l3.6 2.8c2.1-2 3.6-4.9 3.6-8.4z"/><path fill="#FBBC05" d="M6.4 14.3c-.2-.7-.4-1.5-.4-2.3s.1-1.6.4-2.3L2.8 6.9C2.1 8.5 1.7 10.2 1.7 12s.4 3.5 1.1 5.1l3.6-2.8z"/><path fill="#34A853" d="M12 22.3c2.9 0 5.3-1 7.1-2.6l-3.6-2.8c-1 .7-2.2 1.1-3.5 1.1-2.7 0-5-1.8-5.8-4.3l-3.6 2.8c1.8 3.5 5.3 5.8 9.4 5.8z"/></svg>
            Continue with Google
          </a>
        }
        @if (providers().includes('github')) {
          <a class="oauth" href="/oauth2/authorization/github">
            <svg viewBox="0 0 24 24" width="18" height="18" aria-hidden="true"><path fill="currentColor" d="M12 .5C5.7.5.5 5.7.5 12c0 5.1 3.3 9.4 7.9 10.9.6.1.8-.3.8-.6v-2c-3.2.7-3.9-1.5-3.9-1.5-.5-1.3-1.3-1.7-1.3-1.7-1-.7.1-.7.1-.7 1.2.1 1.8 1.2 1.8 1.2 1 1.8 2.8 1.3 3.5 1 .1-.8.4-1.3.7-1.6-2.6-.3-5.3-1.3-5.3-5.7 0-1.3.5-2.3 1.2-3.1-.1-.3-.5-1.5.1-3.1 0 0 1-.3 3.3 1.2a11.4 11.4 0 0 1 6 0C17.7 4.9 18.7 5.2 18.7 5.2c.6 1.6.2 2.8.1 3.1.8.8 1.2 1.9 1.2 3.1 0 4.4-2.7 5.4-5.3 5.7.4.4.8 1.1.8 2.2v3.3c0 .3.2.7.8.6A11.5 11.5 0 0 0 23.5 12C23.5 5.7 18.3.5 12 .5z"/></svg>
            Continue with GitHub
          </a>
        }
      </div>
    }
  `,
  styles: `
    .or { display: flex; align-items: center; gap: 12px; color: var(--ink-3); font-size: var(--t-sm); margin: 20px 0 14px; }
    .or::before, .or::after { content: ''; flex: 1; height: 1px; background: var(--rule); }
    .btns { display: grid; gap: 10px; }
    .oauth {
      display: flex; align-items: center; justify-content: center; gap: 10px; height: 46px; border-radius: 10px;
      border: 1px solid var(--rule); background: var(--paper); color: var(--ink); text-decoration: none; font-weight: 500;
      transition: background-color .15s var(--ease-out), border-color .15s var(--ease-out);
    }
    .oauth:hover { background: var(--paper-2); border-color: var(--ink-3); }
  `,
})
export class OAuthButtonsComponent {
  protected readonly providers = signal<string[]>([]);
  constructor() {
    if (!isPlatformBrowser(inject(PLATFORM_ID))) return; // not while pre-rendering; the API isn't there
    inject(AuthService).providers().subscribe({ next: (p) => this.providers.set(p), error: () => {} });
  }
}
