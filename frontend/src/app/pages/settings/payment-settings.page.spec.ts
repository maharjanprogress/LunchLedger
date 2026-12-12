import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideNoopAnimations } from '@angular/platform-browser/animations';
import { ActivatedRoute, Router, convertToParamMap } from '@angular/router';
import { QrCode } from '../../core/models';
import { Toast } from '../../core/toast.service';
import { MAX_QR_CODES, PaymentSettingsPage } from './payment-settings.page';

describe('PaymentSettingsPage', () => {
  let http: HttpTestingController;
  let toast: jasmine.SpyObj<Toast>;
  let router: jasmine.SpyObj<Router>;

  function setup(query: Record<string, string> = {}) {
    toast = jasmine.createSpyObj<Toast>('Toast', ['ok', 'error']);
    router = jasmine.createSpyObj<Router>('Router', ['navigate']);
    TestBed.configureTestingModule({
      imports: [PaymentSettingsPage],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideNoopAnimations(),
        { provide: Toast, useValue: toast }, { provide: Router, useValue: router },
        { provide: ActivatedRoute, useValue: { snapshot: { queryParamMap: convertToParamMap(query) } } }],
    });
    http = TestBed.inject(HttpTestingController);
    spyOn(URL, 'createObjectURL').and.returnValue('blob:qr');
    spyOn(URL, 'revokeObjectURL');
  }

  function render(qrCodes: QrCode[]) {
    const f = TestBed.createComponent(PaymentSettingsPage);
    http.expectOne('/api/payment-qr').flush(qrCodes);
    http.expectOne('/api/gmail').flush({ available: false, status: 'DISCONNECTED', monitoring: false, keywords: ['lunchledger'], senders: [],
      intervalMinutes: 15, intervalOptions: [15], maxAutoAmount: 100000, reviewCount: 0 });
    f.detectChanges();
    TestBed.flushEffects();
    http.match((r) => r.url.endsWith('/image')).forEach((r) => r.flush(new Blob()));
    return f;
  }

  afterEach(() => http.verify());

  it('explains QR codes when there are none', () => {
    setup();
    const f = render([]);
    expect(f.nativeElement.textContent).toContain('No QR codes yet');
  });

  it('lists QR codes and stops offering more at the limit', () => {
    setup();
    const codes = Array.from({ length: MAX_QR_CODES }, (_, i) => ({
      id: i + 1, label: `QR ${i + 1}`, details: i === 0 ? 'Asha Shrestha\n0011223344' : undefined,
      contentType: 'image/png', sizeBytes: 100, createdAt: '2026-12-12T10:00:00Z',
    }));
    const f = render(codes);

    expect(f.nativeElement.querySelectorAll('.qr').length).toBe(MAX_QR_CODES);
    expect(f.nativeElement.textContent).toContain('Asha Shrestha');
    expect(f.nativeElement.textContent).toContain(`${MAX_QR_CODES} of ${MAX_QR_CODES} used`);
    expect(Array.from(f.nativeElement.querySelectorAll('button')).some((b) => (b as HTMLElement).textContent?.includes('Add QR code'))).toBeFalse();
  });

  it('says what happened when Google sends the user back, then tidies the address', () => {
    setup({ gmailError: 'Google sign-in was cancelled.' });
    render([]);
    expect(toast.ok).toHaveBeenCalledWith('Google sign-in was cancelled.');
    expect(router.navigate).toHaveBeenCalledWith([], jasmine.objectContaining({ queryParams: {}, replaceUrl: true }));
  });

  it('confirms a fresh connection', () => {
    setup({ gmail: 'connected' });
    render([]);
    expect(toast.ok).toHaveBeenCalledWith(jasmine.stringContaining('Gmail connected'));
  });
});
