import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { provideNoopAnimations } from '@angular/platform-browser/animations';
import { QR_MAX_BYTES, QrDialog, qrFileProblem } from './qr.dialog';

describe('QrDialog', () => {
  const png = (bytes = 64) => new File([new Uint8Array(bytes)], 'qr.png', { type: 'image/png' });

  it('accepts only small PNG, JPEG or WebP images', () => {
    expect(qrFileProblem(png())).toBeNull();
    expect(qrFileProblem(new File(['x'], 'qr.jpg', { type: 'image/jpeg' }))).toBeNull();
    expect(qrFileProblem(new File(['<svg/>'], 'qr.svg', { type: 'image/svg+xml' }))).toContain('PNG, JPEG or WebP');
    expect(qrFileProblem(new File(['GIF89a'], 'qr.gif', { type: 'image/gif' }))).toContain('PNG, JPEG or WebP');
    expect(qrFileProblem(png(QR_MAX_BYTES + 1))).toContain('over 1 MB');
  });

  describe('adding', () => {
    let http: HttpTestingController;
    let close: jasmine.Spy;

    beforeEach(() => {
      close = jasmine.createSpy('close');
      TestBed.configureTestingModule({
        imports: [QrDialog],
        providers: [provideHttpClient(), provideHttpClientTesting(), provideNoopAnimations(),
          { provide: MAT_DIALOG_DATA, useValue: {} }, { provide: MatDialogRef, useValue: { close } }],
      });
      http = TestBed.inject(HttpTestingController);
      spyOn(URL, 'createObjectURL').and.returnValue('blob:preview');
      spyOn(URL, 'revokeObjectURL');
    });

    afterEach(() => http.verify());

    function choose(dialog: QrDialog, file: File): void {
      const input = document.createElement('input');
      input.type = 'file';
      const dt = new DataTransfer();
      dt.items.add(file);
      input.files = dt.files;
      dialog.picked(input);
    }

    it('needs an image before uploading', () => {
      const f = TestBed.createComponent(QrDialog);
      f.detectChanges();
      (f.componentInstance as any).form.setValue({ label: 'eSewa', details: '' });
      f.componentInstance.save();
      f.detectChanges();
      expect(f.nativeElement.querySelector('[role="alert"]').textContent).toContain('Choose the QR image');
    });

    it('refuses a file that is too big without uploading it', () => {
      const f = TestBed.createComponent(QrDialog);
      f.detectChanges();
      choose(f.componentInstance, png(QR_MAX_BYTES + 10));
      f.detectChanges();
      expect(f.nativeElement.textContent).toContain('over 1 MB');
      expect(URL.createObjectURL).not.toHaveBeenCalled();
    });

    it('uploads the label, details and image together', () => {
      const f = TestBed.createComponent(QrDialog);
      f.detectChanges();
      const file = png();
      choose(f.componentInstance, file);
      (f.componentInstance as any).form.setValue({ label: '  eSewa ', details: 'Asha · 98XXXXXXXX' });
      f.detectChanges();
      expect(f.nativeElement.querySelector('img.preview').getAttribute('src')).toBe('blob:preview');

      f.componentInstance.save();

      const req = http.expectOne({ method: 'POST', url: '/api/payment-qr' });
      const body = req.request.body as FormData;
      expect(body.get('label')).toBe('eSewa');
      expect(body.get('details')).toBe('Asha · 98XXXXXXXX');
      expect(body.get('file')).toBe(file);
      const saved = { id: 1, label: 'eSewa', contentType: 'image/png', sizeBytes: 64, createdAt: '2026-12-12T10:00:00Z' };
      req.flush(saved);
      expect(close).toHaveBeenCalledWith(saved);
    });
  });
});
