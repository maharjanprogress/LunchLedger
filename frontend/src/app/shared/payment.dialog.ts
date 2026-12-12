import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { toSignal } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { MAT_DIALOG_DATA, MatDialog, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { Observable } from 'rxjs';
import { Api } from '../core/api.service';
import { dateFromIso, errorMessage, isoFromPicker, rs, todayIso } from '../core/format';
import { Colleague, Payment, PaymentMethod, PaymentRequest } from '../core/models';
import { RsPipe } from './pipes';

export interface PaymentDialogData {
  colleagueId?: number;
  payment?: Payment;
  /** Starting values for a new payment, e.g. read from a bank alert that needs review. */
  prefill?: { amount?: number; paidOn?: string; method?: PaymentMethod; note?: string };
  /** A line under the title saying where the payment comes from. */
  context?: string;
  /** Saves a new payment some other way than POST /payments (e.g. against a reviewed email). */
  submit?: (body: PaymentRequest) => Observable<Payment>;
}

@Component({
  standalone: true,
  imports: [ReactiveFormsModule, MatDialogModule, MatButtonModule, MatButtonToggleModule, MatDatepickerModule, MatFormFieldModule, MatIconModule, MatInputModule, MatSelectModule, RsPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <h2 mat-dialog-title>{{ data.payment ? 'Edit payment' : 'Record a payment' }}</h2>
    <mat-dialog-content>
      @if (data.context) { <p class="context">{{ data.context }}</p> }
      <form [formGroup]="form" (ngSubmit)="save()" id="payment-form" class="grid">
        <mat-form-field class="full">
          <mat-label>Who paid you?</mat-label>
          <mat-select formControlName="colleagueId" required>
            @for (c of people(); track c.id) {
              <mat-option [value]="c.id">
                {{ c.name }}
                <span class="opt-bal">· {{ c.totals.balance > 0 ? 'owes ' + (c.totals.balance | rs) : c.totals.balance < 0 ? 'in credit' : 'settled' }}</span>
              </mat-option>
            }
          </mat-select>
          @if (form.controls.colleagueId.invalid) { <mat-error>Pick who paid</mat-error> }
        </mat-form-field>

        <mat-form-field floatLabel="always">
          <mat-label>Amount</mat-label>
          <span matTextPrefix>Rs.&nbsp;</span>
          <input matInput type="number" inputmode="decimal" min="0.01" step="0.01" formControlName="amount" required>
          @if (form.controls.amount.invalid) { <mat-error>Enter an amount above 0</mat-error> }
        </mat-form-field>
        <mat-form-field>
          <mat-label>Paid on</mat-label>
          <input matInput [matDatepicker]="picker" formControlName="paidOn" [max]="maxDate" required>
          <mat-datepicker-toggle matIconSuffix [for]="picker" />
          <mat-datepicker #picker />
        </mat-form-field>

        @if (selected(); as c) {
          @if (c.totals.balance > 0 && !data.payment) {
            <button type="button" mat-stroked-button class="full quick" (click)="fillBalance(c)">
              <mat-icon>done_all</mat-icon> Settle full balance · {{ c.totals.balance | rs }}
            </button>
          }
        }

        <div class="full method">
          <span class="lab">How?</span>
          <mat-button-toggle-group formControlName="method" aria-label="Payment method">
            <mat-button-toggle value="CASH">Cash</mat-button-toggle>
            <mat-button-toggle value="WALLET">Wallet</mat-button-toggle>
            <mat-button-toggle value="BANK_TRANSFER">Bank</mat-button-toggle>
            <mat-button-toggle value="OTHER">Other</mat-button-toggle>
          </mat-button-toggle-group>
        </div>

        <mat-form-field class="full">
          <mat-label>Note (optional)</mat-label>
          <input matInput formControlName="note" maxlength="500" placeholder="e.g. eSewa, ref 4F2K">
        </mat-form-field>
        @if (error()) { <p class="full err" role="alert">{{ error() }}</p> }
      </form>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close type="button">Cancel</button>
      <button mat-flat-button type="submit" form="payment-form" [disabled]="busy()">{{ data.payment ? 'Save changes' : 'Record payment' }}</button>
    </mat-dialog-actions>
  `,
  styles: `
    .grid { display: grid; grid-template-columns: 1fr 1fr; gap: 4px 12px; padding-top: 6px; }
    .full { grid-column: 1 / -1; }
    .quick { justify-self: start; margin-bottom: 8px; }
    .method { display: grid; gap: 6px; margin-bottom: 12px; }
    /* The grid stretches the group to full width, so the four options share it equally. */
    .method mat-button-toggle { flex: 1; }
    .lab { font-size: var(--t-sm); color: var(--ink-2); }
    .opt-bal { color: var(--ink-3); font-size: var(--t-sm); }
    .err { color: var(--danger); font-size: var(--t-sm); }
    .context { color: var(--ink-2); font-size: var(--t-sm); margin-bottom: 8px; overflow-wrap: anywhere; }
    @media (max-width: 520px) { .grid { grid-template-columns: 1fr; } }
  `,
})
export class PaymentDialog {
  protected data = inject<PaymentDialogData>(MAT_DIALOG_DATA);
  private api = inject(Api);
  private ref = inject(MatDialogRef<PaymentDialog, Payment>);
  protected maxDate = dateFromIso(todayIso());
  protected busy = signal(false);
  protected error = signal<string | null>(null);
  protected people = signal<Colleague[]>([]);

  protected form = inject(FormBuilder).group({
    colleagueId: [this.data.payment?.colleagueId ?? this.data.colleagueId ?? null as number | null, Validators.required],
    amount: [this.data.payment?.amount ?? this.data.prefill?.amount ?? null as number | null, [Validators.required, Validators.min(0.01)]],
    paidOn: [dateFromIso(this.data.payment?.paidOn ?? this.data.prefill?.paidOn ?? todayIso()), Validators.required],
    method: [(this.data.payment?.method ?? this.data.prefill?.method ?? 'CASH') as PaymentMethod],
    note: [this.data.payment?.note ?? this.data.prefill?.note ?? ''],
  });
  private colleagueId = toSignal(this.form.controls.colleagueId.valueChanges, { initialValue: this.form.controls.colleagueId.value });
  protected selected = computed(() => this.people().find((c) => c.id === this.colleagueId()));

  constructor() {
    this.api.colleagues(!!this.data.payment).subscribe((list) => this.people.set(list.filter((c) => !c.self)));
  }

  fillBalance(c: Colleague): void {
    this.form.controls.amount.setValue(c.totals.balance);
  }

  save(): void {
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    const v = this.form.getRawValue();
    const body = { colleagueId: v.colleagueId!, amount: Number(v.amount), paidOn: isoFromPicker(v.paidOn!), method: v.method!, note: v.note || null };
    this.busy.set(true);
    const req = this.data.payment ? this.api.updatePayment(this.data.payment.id, body)
      : this.data.submit ? this.data.submit(body) : this.api.createPayment(body);
    req.subscribe({
      next: (p) => this.ref.close(p),
      error: (e) => { this.busy.set(false); this.error.set(errorMessage(e)); },
    });
  }
}

export function openPaymentDialog(dialog: MatDialog, data: PaymentDialogData = {}): Observable<Payment | undefined> {
  return dialog.open(PaymentDialog, { data, width: '520px', maxWidth: '94vw', autoFocus: 'first-tabbable' }).afterClosed();
}

export function paymentToast(p: Payment): string {
  return `Got it: ${rs(p.amount)} from ${p.colleagueName}.`;
}
