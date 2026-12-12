import { ChangeDetectionStrategy, Component, PLATFORM_ID, effect, inject, input, signal } from '@angular/core';
import { isPlatformBrowser } from '@angular/common';
import { MatIconModule } from '@angular/material/icon';
import { Api } from '../core/api.service';

/**
 * A payment QR image. Images need the auth header, so they're fetched as blobs and shown through an
 * object URL, which is released when the component goes away.
 */
@Component({
  selector: 'll-qr-image',
  standalone: true,
  imports: [MatIconModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (url(); as u) {
      <img [src]="u" [alt]="alt()">
    } @else if (failed()) {
      <span class="ph" role="img" [attr.aria-label]="'Couldn\\'t load ' + alt()"><mat-icon aria-hidden="true">broken_image</mat-icon></span>
    } @else {
      <span class="ph" aria-hidden="true"></span>
    }
  `,
  styles: `
    :host { display: block; aspect-ratio: 1; background: #fff; border: 1px solid var(--rule); border-radius: var(--radius-sm); overflow: hidden; }
    img { display: block; width: 100%; height: 100%; object-fit: contain; }
    .ph { display: grid; place-items: center; width: 100%; height: 100%; color: var(--ink-3); background: var(--paper-2); }
  `,
})
export class QrImageComponent {
  readonly qrId = input.required<number>();
  readonly alt = input('Payment QR code');
  protected url = signal<string | null>(null);
  protected failed = signal(false);

  constructor() {
    const api = inject(Api);
    const browser = isPlatformBrowser(inject(PLATFORM_ID));
    effect((onCleanup) => {
      const id = this.qrId();
      if (!browser) return;
      let objectUrl: string | null = null;
      const sub = api.qrImage(id).subscribe({
        next: (blob) => {
          objectUrl = URL.createObjectURL(blob);
          this.url.set(objectUrl);
        },
        error: () => this.failed.set(true),
      });
      onCleanup(() => {
        sub.unsubscribe();
        if (objectUrl) URL.revokeObjectURL(objectUrl);
      });
    });
  }
}
