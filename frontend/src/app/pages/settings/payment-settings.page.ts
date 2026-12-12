import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { ActivatedRoute, Router } from '@angular/router';
import { Api } from '../../core/api.service';
import { QrCode } from '../../core/models';
import { Toast } from '../../core/toast.service';
import { confirm } from '../../shared/confirm.dialog';
import { EmptyComponent } from '../../shared/empty.component';
import { QrImageComponent } from '../../shared/qr-image.component';
import { GmailSettingsComponent } from './gmail-settings.component';
import { openQrDialog } from './qr.dialog';

export const MAX_QR_CODES = 5;

@Component({
  standalone: true,
  imports: [MatButtonModule, MatIconModule, MatMenuModule, MatProgressSpinnerModule, EmptyComponent, QrImageComponent, GmailSettingsComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page narrow">
      <header class="page-head">
        <div>
          <h1>Payment settings</h1>
          <p class="sub">How friends pay you back, and how LunchLedger can record it for you.</p>
        </div>
      </header>

      <section class="sheet" aria-labelledby="qr-h">
        <div class="sheet-head">
          <h2 id="qr-h">Payment QR codes</h2>
          @if (qrCodes(); as list) {
            @if (list.length < maxQr) {
              <button mat-button (click)="addQr()"><mat-icon>add</mat-icon>Add QR code</button>
            } @else {
              <span class="small muted">{{ maxQr }} of {{ maxQr }} used</span>
            }
          }
        </div>
        @if (qrCodes(); as list) {
          @if (list.length) {
            <div class="sheet-body">
              <ul class="qr-grid">
                @for (q of list; track q.id) {
                  <li class="qr">
                    <ll-qr-image [qrId]="q.id" [alt]="q.label + ' QR code'" />
                    <div class="qr-text">
                      <b>{{ q.label }}</b>
                      @if (q.details) { <span class="small muted">{{ q.details }}</span> }
                    </div>
                    <button mat-icon-button [matMenuTriggerFor]="m" [attr.aria-label]="'Actions for ' + q.label"><mat-icon>more_vert</mat-icon></button>
                    <mat-menu #m="matMenu">
                      <button mat-menu-item (click)="editQr(q)"><mat-icon>edit</mat-icon>Edit</button>
                      <button mat-menu-item (click)="removeQr(q)"><mat-icon>delete</mat-icon>Delete</button>
                    </mat-menu>
                  </li>
                }
              </ul>
              <p class="small muted">Friends linked to your colleagues see these on their tab, so they can scan and pay you.</p>
            </div>
          } @else {
            <ll-empty icon="qr_code_2" title="No QR codes yet"
                      text="Add your eSewa, Khalti or bank QR. Friends who owe you see it on their tab and can scan it to pay.">
              <button mat-stroked-button (click)="addQr()"><mat-icon>add</mat-icon>Add QR code</button>
            </ll-empty>
          }
        } @else {
          <div class="loading"><mat-spinner diameter="28" /></div>
        }
      </section>

      <ll-gmail-settings />
    </div>
  `,
  styles: `
    .narrow { max-width: 960px; }
    .sheet + ll-gmail-settings { margin-top: 20px; }
    .qr-grid { list-style: none; margin: 0 0 14px; padding: 0; display: grid; grid-template-columns: repeat(auto-fill, minmax(180px, 1fr)); gap: 16px; }
    .qr { display: grid; grid-template-columns: minmax(0, 1fr) 40px; gap: 8px 4px; align-items: start; }
    .qr > ll-qr-image { grid-column: 1 / -1; }
    .qr-text { display: grid; gap: 2px; min-width: 0; padding-top: 6px; }
    .qr-text > b { overflow-wrap: anywhere; }
    .qr-text > span { white-space: pre-line; overflow-wrap: anywhere; }
    @media (max-width: 420px) { .qr-grid { grid-template-columns: 1fr 1fr; gap: 12px; } }
  `,
})
export class PaymentSettingsPage {
  private api = inject(Api);
  private dialog = inject(MatDialog);
  private toast = inject(Toast);
  protected readonly maxQr = MAX_QR_CODES;
  protected qrCodes = signal<QrCode[] | null>(null);

  constructor() {
    this.loadQr();
    this.handleGoogleReturn();
  }

  private loadQr(): void {
    this.api.qrCodes().subscribe({ next: (l) => this.qrCodes.set(l), error: (e) => { this.qrCodes.set([]); this.toast.error(e); } });
  }

  /** Google sends the user back here with ?gmail=connected or ?gmailError=…; say what happened, then tidy the URL. */
  private handleGoogleReturn(): void {
    const route = inject(ActivatedRoute);
    const router = inject(Router);
    const q = route.snapshot.queryParamMap;
    const msg = GmailSettingsComponent.callbackMessage(q.get('gmail'), q.get('gmailError'));
    if (!msg) return;
    this.toast.ok(msg.text);
    router.navigate([], { relativeTo: route, queryParams: {}, replaceUrl: true });
  }

  addQr(): void {
    openQrDialog(this.dialog).subscribe((q) => {
      if (!q) return;
      this.toast.ok(`Added “${q.label}”.`);
      this.loadQr();
    });
  }

  editQr(q: QrCode): void {
    openQrDialog(this.dialog, { qr: q }).subscribe((x) => { if (x) { this.toast.ok('QR code saved.'); this.loadQr(); } });
  }

  removeQr(q: QrCode): void {
    confirm(this.dialog, { title: `Delete “${q.label}”?`, message: 'Friends will no longer see this QR code on their tab.', confirm: 'Delete', danger: true })
      .subscribe((ok) => ok && this.api.deleteQrCode(q.id).subscribe({
        next: () => { this.toast.ok('QR code deleted.'); this.loadQr(); },
        error: (e) => this.toast.error(e),
      }));
  }
}
