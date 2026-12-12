import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideNoopAnimations } from '@angular/platform-browser/animations';
import { provideRouter } from '@angular/router';
import { PayTo, TabDetail } from '../../core/models';
import { TabDetailPage } from './tab-detail.page';

function detail(balance: number, payTo: Partial<PayTo> = {}): TabDetail {
  const totals = { totalOwed: 500, takenOver: 0, totalPaid: 500 - balance, handedOver: 0, balance, unpaidCount: balance > 0 ? 1 : 0 };
  return {
    tab: { tabId: 7, owner: { id: 2, username: 'asha', fullName: 'Asha Shrestha' }, listedAs: 'Ram', totals },
    ledger: { totals, entries: [] },
    payTo: { qrCodes: [], canCheck: false, ...payTo },
  };
}

const qr = { id: 4, label: 'eSewa', contentType: 'image/png', sizeBytes: 100, createdAt: '2026-12-12T10:00:00Z' };

describe('TabDetailPage', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [TabDetailPage],
      providers: [provideHttpClient(), provideHttpClientTesting(), provideNoopAnimations(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  function render(d: TabDetail): ComponentFixture<TabDetailPage> {
    const f = TestBed.createComponent(TabDetailPage);
    f.componentRef.setInput('id', '7');
    f.detectChanges();
    http.expectOne('/api/tabs/7').flush(d);
    f.detectChanges();
    expect(f.nativeElement.textContent).not.toContain('{{');
    return f;
  }

  const button = (f: ComponentFixture<unknown>, label: string) =>
    Array.from((f.nativeElement as HTMLElement).querySelectorAll('button')).find((b) => b.textContent?.includes(label)) as HTMLButtonElement | undefined;

  it('makes paying by QR the main action while you owe', () => {
    const f = render(detail(300, { qrCodes: [qr] }));
    expect(button(f, 'Pay with QR')?.hasAttribute('mat-flat-button')).toBeTrue();
  });

  it('keeps the QR quieter once settled', () => {
    const f = render(detail(0, { qrCodes: [qr] }));
    expect(button(f, 'Pay with QR')).toBeUndefined();
    expect(button(f, 'Payment QR')?.hasAttribute('mat-stroked-button')).toBeTrue();
  });

  it('shows no payment actions when the owner has none set up', () => {
    const f = render(detail(300));
    expect(button(f, 'QR')).toBeUndefined();
    expect(button(f, 'check now')).toBeUndefined();
    expect(f.nativeElement.textContent).toContain('Let Asha know');
  });

  it('tells the payer what to write in the remarks', () => {
    const f = render(detail(300, { remarkHint: 'lunch ram90', canCheck: true }));
    expect(f.nativeElement.textContent).toContain('Write “lunch ram90” in the remarks');
  });

  it("checks the owner's email when the payer says they've paid", () => {
    const f = render(detail(300, { canCheck: true, remarkHint: 'lunch ram90' }));

    button(f, "I've paid, check now")!.click();
    const req = http.expectOne({ method: 'POST', url: '/api/tabs/7/check-payment' });
    req.flush({ outcome: 'RECORDED', amount: 300, checkAvailableAt: new Date(Date.now() + 120_000).toISOString() });
    http.expectOne('/api/tabs/7').flush(detail(0, { canCheck: true }));
    f.detectChanges();

    expect(f.nativeElement.querySelector('[role="status"]').textContent).toContain('Found it: your payment of Rs. 300.00 is recorded');
    expect(button(f, "I've paid, check now")!.disabled).toBeTrue();
  });

  it('says when nothing has arrived yet', () => {
    const f = render(detail(300, { canCheck: true }));

    button(f, "I've paid, check now")!.click();
    http.expectOne('/api/tabs/7/check-payment').flush({ outcome: 'NOT_FOUND' });
    f.detectChanges();

    expect(f.nativeElement.querySelector('[role="status"]').textContent).toContain('No new payment alert yet');
  });

  it('shows the server reason when a check is refused', () => {
    const f = render(detail(300, { canCheck: true }));

    button(f, "I've paid, check now")!.click();
    http.expectOne('/api/tabs/7/check-payment').flush({ message: 'Gmail was checked moments ago. Try again in a couple of minutes.' },
      { status: 429, statusText: 'Too Many Requests' });
    http.expectOne('/api/tabs/7').flush(detail(300, { canCheck: true, checkAvailableAt: new Date(Date.now() + 60_000).toISOString() }));
    f.detectChanges();

    expect(f.nativeElement.querySelector('[role="status"]').textContent).toContain('checked moments ago');
    expect(button(f, "I've paid, check now")!.disabled).toBeTrue();
  });
});
