import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { QrImageComponent } from './qr-image.component';

describe('QrImageComponent', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [QrImageComponent], providers: [provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    spyOn(URL, 'createObjectURL').and.returnValue('blob:qr-1');
    spyOn(URL, 'revokeObjectURL');
  });

  afterEach(() => http.verify());

  it('loads the image with the API (so the sign-in header is sent) and frees it afterwards', () => {
    const f = TestBed.createComponent(QrImageComponent);
    f.componentRef.setInput('qrId', 3);
    f.componentRef.setInput('alt', 'eSewa QR code');
    f.detectChanges();
    TestBed.flushEffects();

    const req = http.expectOne('/api/payment-qr/3/image');
    expect(req.request.responseType).toBe('blob');
    req.flush(new Blob(['png'], { type: 'image/png' }));
    f.detectChanges();

    const img: HTMLImageElement = f.nativeElement.querySelector('img');
    expect(img.getAttribute('src')).toBe('blob:qr-1');
    expect(img.alt).toBe('eSewa QR code');

    f.destroy();
    expect(URL.revokeObjectURL).toHaveBeenCalledWith('blob:qr-1');
  });

  it('shows a placeholder when the image is gone', () => {
    const f = TestBed.createComponent(QrImageComponent);
    f.componentRef.setInput('qrId', 9);
    f.detectChanges();
    TestBed.flushEffects();
    http.expectOne('/api/payment-qr/9/image').flush(new Blob(), { status: 404, statusText: 'Not Found' });
    f.detectChanges();

    expect(f.nativeElement.querySelector('img')).toBeNull();
    expect(f.nativeElement.querySelector('[role="img"]')).not.toBeNull();
  });
});
