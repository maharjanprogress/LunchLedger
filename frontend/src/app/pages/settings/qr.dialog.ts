import { ChangeDetectionStrategy, Component, DestroyRef, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialog, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { Observable } from 'rxjs';
import { Api } from '../../core/api.service';
import { errorMessage } from '../../core/format';
import { QrCode } from '../../core/models';
import { QrImageComponent } from '../../shared/qr-image.component';

export interface QrDialogData { qr?: QrCode; }

export const QR_MAX_BYTES = 1024 * 1024;
export const QR_TYPES = ['image/png', 'image/jpeg', 'image/webp'];

/** Why a picked file can't be uploaded, or null if it's fine. The server checks the bytes again. */
export function qrFileProblem(file: File): string | null {
  if (!QR_TYPES.includes(file.type)) return 'Choose a PNG, JPEG or WebP image.';
  if (file.size > QR_MAX_BYTES) return 'That image is over 1 MB. A screenshot of the QR usually is much smaller.';
  return null;
}

@Component({
  standalone: true,
  imports: [ReactiveFormsModule, MatDialogModule, MatButtonModule, MatFormFieldModule, MatIconModule, MatInputModule, QrImageComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <h2 mat-dialog-title>{{ data.qr ? 'Edit QR code' : 'Add a QR code' }}</h2>
    <mat-dialog-content>
      <form [formGroup]="form" (ngSubmit)="save()" id="qr-form" class="grid">
        <div class="pick">
          @if (data.qr) {
            <ll-qr-image [qrId]="data.qr.id" [alt]="data.qr.label + ' QR code'" />
          } @else if (preview()) {
            <img class="preview" [src]="preview()" alt="Chosen QR image">
          } @else {
            <button type="button" class="drop" (click)="file.click()">
              <mat-icon aria-hidden="true">qr_code_2</mat-icon><span>Choose image</span>
            </button>
          }
          <input #file type="file" hidden [accept]="types" (change)="picked(file)" data-testid="qr-file">
        </div>
        <div class="fields">
          <mat-form-field>
            <mat-label>Label</mat-label>
            <input matInput formControlName="label" maxlength="60" required placeholder="e.g. eSewa, Nabil Bank">
            @if (form.controls.label.invalid) { <mat-error>Give it a short name</mat-error> }
          </mat-form-field>
          <mat-form-field>
            <mat-label>Details (optional)</mat-label>
            <textarea matInput formControlName="details" maxlength="500" rows="3" placeholder="Account name, number or wallet ID"></textarea>
            <mat-hint align="end">{{ form.controls.details.value.length }}/500</mat-hint>
          </mat-form-field>
          @if (!data.qr) {
            @if (chosen(); as f) {
              <p class="small muted chosen">{{ f.name }} <button type="button" mat-button (click)="file.click()">Change</button></p>
            }
            <p class="small muted">PNG, JPEG or WebP, up to 1 MB.</p>
          } @else {
            <p class="small muted">To use a different image, add a new QR code and delete this one.</p>
          }
        </div>
        @if (error()) { <p class="full err" role="alert">{{ error() }}</p> }
      </form>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close type="button">Cancel</button>
      <button mat-flat-button type="submit" form="qr-form" [disabled]="busy()">{{ data.qr ? 'Save' : 'Add QR code' }}</button>
    </mat-dialog-actions>
  `,
  styles: `
    .grid { display: grid; grid-template-columns: 160px minmax(0, 1fr); gap: 16px; padding-top: 6px; align-items: start; }
    .full { grid-column: 1 / -1; }
    .pick ll-qr-image, .preview, .drop { width: 160px; height: 160px; }
    .preview { object-fit: contain; background: #fff; border: 1px solid var(--rule); border-radius: var(--radius-sm); }
    .drop { display: grid; place-content: center; justify-items: center; gap: 6px; border: 1.5px dashed var(--rule); border-radius: var(--radius-sm);
      background: var(--paper-2); color: var(--ink-2); font: inherit; cursor: pointer; }
    .drop:hover, .drop:focus-visible { border-color: var(--ballpoint); color: var(--ballpoint); }
    .drop > mat-icon { width: 36px; height: 36px; font-size: 36px; }
    .fields { display: grid; gap: 14px; min-width: 0; }
    .chosen { display: flex; align-items: center; gap: 4px; overflow-wrap: anywhere; }
    .err { color: var(--danger); font-size: var(--t-sm); }
    @media (max-width: 520px) { .grid { grid-template-columns: 1fr; justify-items: stretch; } .pick { justify-self: center; } }
  `,
})
export class QrDialog {
  protected data = inject<QrDialogData>(MAT_DIALOG_DATA);
  private api = inject(Api);
  private ref = inject(MatDialogRef<QrDialog, QrCode>);
  protected types = QR_TYPES.join(',');
  protected busy = signal(false);
  protected error = signal<string | null>(null);
  protected chosen = signal<File | null>(null);
  protected preview = signal<string | null>(null);

  protected form = inject(FormBuilder).nonNullable.group({
    label: [this.data.qr?.label ?? '', [Validators.required, Validators.maxLength(60), Validators.pattern(/\S/)]],
    details: [this.data.qr?.details ?? '', Validators.maxLength(500)],
  });

  constructor() {
    inject(DestroyRef).onDestroy(() => this.revokePreview());
  }

  picked(input: HTMLInputElement): void {
    const file = input.files?.[0];
    input.value = '';
    if (!file) return;
    const problem = qrFileProblem(file);
    if (problem) { this.error.set(problem); return; }
    this.error.set(null);
    this.revokePreview();
    this.chosen.set(file);
    this.preview.set(URL.createObjectURL(file));
  }

  save(): void {
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    const file = this.chosen();
    if (!this.data.qr && !file) { this.error.set('Choose the QR image to upload.'); return; }
    const v = this.form.getRawValue();
    const body = { label: v.label.trim(), details: v.details.trim() || null };
    this.busy.set(true);
    const req = this.data.qr ? this.api.updateQrCode(this.data.qr.id, body) : this.api.uploadQrCode(body, file!);
    req.subscribe({
      next: (qr) => this.ref.close(qr),
      error: (e) => { this.busy.set(false); this.error.set(errorMessage(e)); },
    });
  }

  private revokePreview(): void {
    const p = this.preview();
    if (p) URL.revokeObjectURL(p);
  }
}

export function openQrDialog(dialog: MatDialog, data: QrDialogData = {}): Observable<QrCode | undefined> {
  return dialog.open(QrDialog, { data, width: '560px', maxWidth: '94vw', autoFocus: 'first-tabbable' }).afterClosed();
}
