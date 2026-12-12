import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { Clipboard } from '@angular/cdk/clipboard';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MAT_DIALOG_DATA, MatDialog, MatDialogModule } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { Observable } from 'rxjs';
import { PayTo } from '../../core/models';
import { RsPipe } from '../../shared/pipes';
import { QrImageComponent } from '../../shared/qr-image.component';

export interface PayQrData { ownerName: string; balance: number; payTo: PayTo; }
/** 'check': the payer says they've paid and wants the owner's email checked now. */
export type PayQrResult = 'check' | undefined;

@Component({
  standalone: true,
  imports: [MatDialogModule, MatButtonModule, MatButtonToggleModule, MatIconModule, QrImageComponent, RsPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <h2 mat-dialog-title>Pay {{ data.ownerName }}</h2>
    <mat-dialog-content>
      @if (data.balance > 0) { <p class="owe">You owe <b class="amt">{{ data.balance | rs }}</b>.</p> }
      @if (data.payTo.qrCodes.length > 1) {
        <mat-button-toggle-group [value]="index()" (change)="index.set($event.value)" aria-label="Payment QR code" class="pick">
          @for (q of data.payTo.qrCodes; track q.id; let i = $index) { <mat-button-toggle [value]="i">{{ q.label }}</mat-button-toggle> }
        </mat-button-toggle-group>
      }
      @if (current(); as q) {
        <figure>
          <ll-qr-image [qrId]="q.id" [alt]="q.label + ' QR code for ' + data.ownerName" />
          <figcaption>
            <b>{{ q.label }}</b>
            @if (q.details) { <span>{{ q.details }}</span> }
          </figcaption>
        </figure>
      }
      @if (data.payTo.remarkHint; as hint) {
        <div class="remark">
          <p>Write this in the payment remarks so it's recorded for you automatically:</p>
          <div class="code">
            <code>{{ hint }}</code>
            <button mat-stroked-button type="button" (click)="copy(hint)">
              <mat-icon>{{ copied() ? 'check' : 'content_copy' }}</mat-icon>{{ copied() ? 'Copied' : 'Copy' }}
            </button>
          </div>
        </div>
      } @else {
        <p class="small muted">After paying, let {{ firstName }} know so they can record it.</p>
      }
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close type="button">Close</button>
      @if (data.payTo.canCheck) {
        <button mat-flat-button type="button" [mat-dialog-close]="'check'"><mat-icon>refresh</mat-icon>I've paid, check now</button>
      }
    </mat-dialog-actions>
  `,
  styles: `
    .owe { margin-bottom: 12px; }
    .pick { margin-bottom: 12px; max-width: 100%; overflow-x: auto; }
    figure { margin: 0; display: grid; justify-items: center; gap: 10px; }
    /* Small enough on a phone that the remark to copy stays in view below it. */
    figure > ll-qr-image { width: min(300px, 100%, 30vh); }
    figcaption { display: grid; gap: 2px; text-align: center; }
    figcaption > span { color: var(--ink-2); font-size: var(--t-sm); white-space: pre-line; overflow-wrap: anywhere; }
    .remark { margin-top: 16px; padding-top: 12px; border-top: 1px solid var(--rule); display: grid; gap: 8px; }
    .remark > p { font-size: var(--t-sm); color: var(--ink-2); }
    .code { display: flex; gap: 8px; align-items: center; flex-wrap: wrap; }
    code { font-family: ui-monospace, SFMono-Regular, Menlo, monospace; font-size: var(--t-md); padding: 6px 10px;
      background: var(--paper-2); border: 1px solid var(--rule); border-radius: var(--radius-sm); overflow-wrap: anywhere; }
  `,
})
export class PayQrDialog {
  protected data = inject<PayQrData>(MAT_DIALOG_DATA);
  private clipboard = inject(Clipboard);
  protected index = signal(0);
  protected current = computed(() => this.data.payTo.qrCodes[this.index()]);
  protected copied = signal(false);
  protected firstName = this.data.ownerName.split(' ')[0];

  copy(text: string): void {
    this.copied.set(this.clipboard.copy(text));
  }
}

export function openPayQrDialog(dialog: MatDialog, data: PayQrData): Observable<PayQrResult> {
  return dialog.open(PayQrDialog, { data, width: '440px', maxWidth: '94vw', autoFocus: 'dialog' }).afterClosed();
}
