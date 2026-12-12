import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideNoopAnimations } from '@angular/platform-browser/animations';
import { GmailActivity, GmailMessage, GmailSettings } from '../../core/models';
import { BROWSER_REDIRECT, GmailSettingsComponent } from './gmail-settings.component';

function settings(over: Partial<GmailSettings> = {}): GmailSettings {
  return {
    available: true, status: 'DISCONNECTED', monitoring: false, keywords: ['lunchledger'], senders: [], intervalMinutes: 15,
    intervalOptions: [15, 30, 60, 120, 360, 720, 1440], maxAutoAmount: 100000, reviewCount: 0, ...over,
  };
}

const active = (over: Partial<GmailSettings> = {}) => settings({
  status: 'ACTIVE', monitoring: true, gmailAddress: 'asha.alerts@gmail.com',
  monitoringSince: '2026-12-10T04:00:00Z', lastSyncAt: new Date().toISOString(), lastSuccessAt: new Date().toISOString(),
  nextSyncAt: new Date(Date.now() + 10 * 60_000).toISOString(), lastRunCredited: 1, lastRunReview: 0,
  senders: [{ address: 'txn@bank.example.np', method: 'BANK_TRANSFER', includesRemarks: true }], ...over,
});

const reviewItem: GmailMessage = {
  id: 5, receivedAt: '2026-12-12T05:00:00Z', sender: 'alerts@bank.example.np', subject: 'Credit alert', outcome: 'REVIEW',
  reason: 'NO_REMARKS', detail: 'This bank doesn\'t show remarks, so it can\'t tell who paid.', amount: 1500,
};

describe('GmailSettingsComponent', () => {
  let http: HttpTestingController;
  let redirect: jasmine.Spy;

  beforeEach(() => {
    redirect = jasmine.createSpy('redirect');
    TestBed.configureTestingModule({
      imports: [GmailSettingsComponent],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideNoopAnimations(), { provide: BROWSER_REDIRECT, useValue: redirect }],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  function render(s: GmailSettings, activity: GmailActivity = { review: [], recent: [] }): ComponentFixture<GmailSettingsComponent> {
    const f = TestBed.createComponent(GmailSettingsComponent);
    http.expectOne('/api/gmail').flush(s);
    if (s.available) http.expectOne('/api/gmail/messages').flush(activity);
    f.detectChanges();
    expect(text(f)).not.toContain('{{');
    return f;
  }

  const text = (f: ComponentFixture<unknown>) => (f.nativeElement as HTMLElement).textContent ?? '';
  const button = (f: ComponentFixture<unknown>, label: string) =>
    Array.from((f.nativeElement as HTMLElement).querySelectorAll('button')).find((b) => b.textContent?.includes(label)) as HTMLButtonElement;

  it('says so when the server has no Gmail set up, and shows no controls', () => {
    const f = render(settings({ available: false }));

    expect(text(f)).toContain("aren't set up on this server");
    expect(button(f, 'Connect Gmail')).toBeUndefined();
  });

  it('connects by sending the browser to the address the server gives', () => {
    const f = render(settings());

    button(f, 'Connect Gmail').click();
    http.expectOne({ method: 'POST', url: '/api/gmail/connect' }).flush({ authorizationUrl: 'https://accounts.google.com/o/oauth2/v2/auth?x=1' });

    expect(redirect).toHaveBeenCalledWith('https://accounts.google.com/o/oauth2/v2/auth?x=1');
  });

  it('only accepts short single-word keywords, at most five', () => {
    const f = render(settings());
    const c = f.componentInstance as any;
    const add = (value: string) => c.addKeyword({ value, chipInput: { clear: () => {} } });

    add('lu');
    expect(c.keywordError()).toContain('3–20 letters');
    add('lunch box');
    expect(c.keywordError()).toContain('3–20 letters');
    add('Lunch');
    expect(c.keywords()).toEqual(['lunchledger', 'lunch']);
    add('lunch');
    expect(c.keywords()).toEqual(['lunchledger', 'lunch']);
    ['pay1', 'pay2', 'pay3'].forEach(add);
    add('pay4');
    expect(c.keywords().length).toBe(5);
    expect(c.keywordError()).toContain('at most 5');
  });

  it('saves keywords, senders and interval', () => {
    const f = render(settings());
    const c = f.componentInstance as any;
    c.senders.at(0).setValue({ address: 'alerts@bank.example.np', method: 'WALLET', includesRemarks: false });
    c.form.controls.intervalMinutes.setValue(60);

    c.save();

    const req = http.expectOne({ method: 'PUT', url: '/api/gmail/settings' });
    expect(req.request.body).toEqual({
      keywords: ['lunchledger'],
      senders: [{ address: 'alerts@bank.example.np', method: 'WALLET', includesRemarks: false }],
      intervalMinutes: 60,
    });
    req.flush(settings({ senders: req.request.body.senders, intervalMinutes: 60 }));
  });

  it('does not save without a valid sender', () => {
    const f = render(settings());
    (f.componentInstance as any).save();
    http.expectNone('/api/gmail/settings');
    expect((f.componentInstance as any).form.invalid).toBeTrue();
  });

  it('shows what it is doing when connected', () => {
    const f = render(active());

    expect(text(f)).toContain('Checking every 15 minutes');
    expect(text(f)).toContain('asha.alerts@gmail.com');
    expect(text(f)).toContain('1 payment recorded');
    expect(button(f, 'Check now').disabled).toBeFalse();
  });

  it('keeps Check now off during the shared cooldown', () => {
    const f = render(active({ checkAvailableAt: new Date(Date.now() + 100_000).toISOString() }));

    expect(button(f, 'Check now').disabled).toBeTrue();
    expect(text(f)).toContain('Can check again in 2 min');
  });

  it('asks to reconnect when Google access stopped', () => {
    const f = render(active({ status: 'NEEDS_RECONNECT', monitoring: false, lastError: 'Google access was revoked or expired.' }));

    expect(text(f)).toContain('Stopped: reconnect Gmail');
    expect(f.nativeElement.querySelector('[role="alert"]').textContent).toContain('Google access was revoked or expired.');
    expect(button(f, 'Reconnect Gmail')).toBeDefined();
    expect(button(f, 'Check now')).toBeUndefined();
  });

  it('lists emails that need review and can dismiss them', () => {
    const f = render(active(), { review: [reviewItem], recent: [] });

    const row = f.nativeElement.querySelector('[data-testid="review-row"]') as HTMLElement;
    expect(row.textContent).toContain('Rs. 1,500.00');
    expect(row.textContent).toContain("can't tell who paid");
    expect(row.textContent).toContain('alerts@bank.example.np');

    button(f, 'Dismiss').click();
    http.expectOne({ method: 'POST', url: '/api/gmail/review/5/dismiss' }).flush(null);
    http.expectOne('/api/gmail/messages').flush({ review: [], recent: [] });
    f.detectChanges();

    expect(f.nativeElement.querySelector('[data-testid="review-row"]')).toBeNull();
    expect(text(f)).toContain('Nothing to review');
  });
});
