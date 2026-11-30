import { isPlatformServer } from '@angular/common';
import { ChangeDetectionStrategy, Component, PLATFORM_ID, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { SamplePageComponent } from '../../shared/sample-page.component';

/** Bookcloth cover on the left with a sample khata page; the form on the right. */
@Component({
  selector: 'll-auth-frame',
  standalone: true,
  imports: [RouterLink, SamplePageComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="frame" [attr.data-ssg]="ssg">
      <section class="cover">
        <a class="brand" routerLink="/"><img src="favicon.svg" alt="" width="36" height="36"><span>LunchLedger</span></a>
        <h1>Who ate what. Who owes what. Sorted.</h1>
        <p class="lede">Tap what each colleague had, and LunchLedger keeps the khata: shares, repayments, and who still owes you.</p>
        <ll-sample-page class="sample" />
      </section>
      <section class="form-side">
        <div class="form-wrap"><ng-content /></div>
      </section>
    </div>
  `,
  styles: `
    .frame { min-height: 100vh; display: grid; grid-template-columns: minmax(0, 1.05fr) minmax(0, 1fr); }
    .cover { background: var(--cloth); color: var(--cloth-ink); padding: 48px 56px; display: flex; flex-direction: column; gap: 20px; justify-content: center; }
    .brand { display: flex; align-items: center; gap: 12px; font-weight: 700; font-size: 22px; position: absolute; top: 32px; color: inherit; text-decoration: none; }
    .brand:focus-visible { outline-color: #fff; }
    .brand img { border-radius: 9px; box-shadow: 0 0 0 1.5px rgba(255,255,255,.5); }
    h1 { font-size: 40px; line-height: 1.1; font-weight: 700; letter-spacing: -0.02em; max-width: 14ch; }
    .lede { color: var(--cloth-ink-2); max-width: 44ch; font-size: 18px; }
    .sample { margin: 12px 0 0; }
    .form-side { background: var(--ground); display: grid; place-items: center; padding: 40px 24px; }
    .form-wrap { width: 100%; max-width: 400px; }
    @media (max-width: 900px) {
      .frame { grid-template-columns: 1fr; }
      .cover { padding: 76px 22px 26px; gap: 12px; }
      .brand { top: 22px; font-size: 19px; }
      h1 { font-size: 28px; max-width: 20ch; }
      .lede { font-size: 16px; }
      .sample { display: none; }
      .form-side { place-items: start center; padding: 24px 18px 40px; }
    }
  `,
})
export class AuthFrameComponent {
  /** Marks the pre-rendered copy; hydration drops it. index.html hides marked pages from signed-in visitors while the app starts. */
  protected readonly ssg = isPlatformServer(inject(PLATFORM_ID)) ? '' : null;
}
