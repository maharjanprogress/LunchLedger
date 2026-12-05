import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { FormArray, FormBuilder, FormControl, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { MAT_DIALOG_DATA, MatDialog, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { Observable } from 'rxjs';
import { Api } from '../core/api.service';
import { dateFromIso, errorMessage, isoFromPicker, rs, todayIso } from '../core/format';
import { Colleague, Handover } from '../core/models';
import { RsPipe } from './pipes';

export interface HandoverDialogData { fromColleagueId: number; handover?: Handover; }

type PartForm = FormGroup<{ colleagueId: FormControl<number | null>; amount: FormControl<number | null> }>;

/** Split someone's outstanding tab among colleagues who take responsibility for it. */
@Component({
  standalone: true,
  imports: [ReactiveFormsModule, MatDialogModule, MatButtonModule, MatDatepickerModule, MatFormFieldModule, MatIconModule, MatInputModule, MatProgressSpinnerModule, MatSelectModule, RsPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (from(); as f) {
      <h2 mat-dialog-title>{{ data.handover ? 'Edit handover of ' + f.name + '’s tab' : 'Hand over ' + f.name + '’s tab' }}</h2>
      <mat-dialog-content>
        <p class="lead">
          @if (available() > 0) {
            {{ f.name }} {{ data.handover ? 'had' : 'owes' }} <b class="amt">{{ available() | rs }}</b>{{ data.handover ? ' to hand over' : '' }}.
            Pick who takes on how much. It moves onto their tab, and {{ f.name }}’s goes down by the same amount.
          } @else {
            {{ f.name }} doesn’t owe anything right now, so there’s nothing to hand over.
          }
        </p>
        <form [formGroup]="form" (ngSubmit)="save()" id="handover-form">
          <div formArrayName="parts" class="parts">
            @for (row of parts.controls; track row; let i = $index) {
              <div class="part" [formGroupName]="i">
                <mat-form-field class="who">
                  <mat-label>Who takes it on?</mat-label>
                  <mat-select formControlName="colleagueId" required>
                    @for (c of options(i); track c.id) {
                      <mat-option [value]="c.id">{{ c.self ? 'Me (I’ll cover it)' : c.name }}@if (c.archived) { <span class="muted"> · archived</span> }</mat-option>
                    }
                  </mat-select>
                  @if (row.controls.colleagueId.invalid) { <mat-error>Pick someone</mat-error> }
                </mat-form-field>
                <mat-form-field class="amount" floatLabel="always">
                  <mat-label>Amount</mat-label>
                  <span matTextPrefix>Rs.&nbsp;</span>
                  <input matInput type="number" inputmode="decimal" min="0.01" step="0.01" formControlName="amount" required>
                  @if (row.controls.amount.invalid) { <mat-error>Above 0</mat-error> }
                </mat-form-field>
                <button mat-icon-button type="button" class="rm" (click)="removeRow(i)" [disabled]="parts.length === 1" [attr.aria-label]="'Remove row ' + (i + 1)">
                  <mat-icon>close</mat-icon>
                </button>
              </div>
            }
          </div>
          <div class="row-actions">
            <button mat-button type="button" (click)="addRow()" [disabled]="parts.length >= people().length"><mat-icon>person_add</mat-icon>Add person</button>
            <button mat-button type="button" (click)="splitEqually()" [disabled]="available() <= 0"><mat-icon>call_split</mat-icon>Split equally</button>
          </div>

          <div class="sum" [class.over]="over()" aria-live="polite">
            <span>Handing over <b>{{ total() | rs }}</b> of {{ available() | rs }}</span>
            <span class="rest">
              @if (over()) { That’s {{ total() - available() | rs }} more than {{ f.name }} owes }
              @else if (rest() > 0) { {{ rest() | rs }} stays on {{ f.name }}’s tab }
              @else if (total() > 0) { {{ f.name }}’s tab is fully covered }
            </span>
          </div>

          <div class="meta">
            <mat-form-field>
              <mat-label>Date</mat-label>
              <input matInput [matDatepicker]="picker" formControlName="handedOn" [max]="maxDate" required>
              <mat-datepicker-toggle matIconSuffix [for]="picker" />
              <mat-datepicker #picker />
            </mat-form-field>
            <mat-form-field>
              <mat-label>Note (optional)</mat-label>
              <input matInput formControlName="note" maxlength="500" placeholder="e.g. Hari was our guest">
            </mat-form-field>
          </div>
          @if (error()) { <p class="err" role="alert">{{ error() }}</p> }
        </form>
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button mat-button mat-dialog-close type="button">Cancel</button>
        <button mat-flat-button type="submit" form="handover-form" [disabled]="busy() || over() || available() <= 0">{{ data.handover ? 'Save changes' : 'Hand over' }}</button>
      </mat-dialog-actions>
    } @else {
      <mat-dialog-content><div class="loading"><mat-spinner diameter="28" /></div></mat-dialog-content>
    }
  `,
  styles: `
    .lead { margin: 0 0 14px; color: var(--ink-2); }
    .lead b { font-size: inherit; }
    .parts { display: grid; gap: 2px; }
    .part { display: grid; grid-template-columns: minmax(0, 1fr) 150px 40px; gap: 10px; align-items: start; }
    .rm { margin-top: 8px; }
    .row-actions { display: flex; flex-wrap: wrap; gap: 4px; margin: -4px 0 10px -8px; }
    .sum { display: flex; flex-wrap: wrap; justify-content: space-between; gap: 4px 16px; padding: 10px 0; margin-bottom: 14px;
           border-top: 1px solid var(--rule); border-bottom: 1px solid var(--rule); font-size: var(--t-sm); }
    .sum b { color: var(--ballpoint); font-variant-numeric: tabular-nums; }
    .sum .rest { color: var(--ink-2); }
    .sum.over .rest { color: var(--danger); font-weight: 500; }
    .meta { display: grid; grid-template-columns: 180px minmax(0, 1fr); gap: 4px 12px; }
    .muted { color: var(--ink-3); }
    .err { color: var(--danger); font-size: var(--t-sm); }
    .loading { display: grid; place-items: center; padding: 32px; }
    @media (max-width: 520px) {
      .part { grid-template-columns: minmax(0, 1fr) 40px; }
      .part .amount { grid-column: 1; grid-row: 2; }
      .part .rm { grid-column: 2; grid-row: 1; }
      .meta { grid-template-columns: 1fr; }
    }
  `,
})
export class HandoverDialog {
  protected data = inject<HandoverDialogData>(MAT_DIALOG_DATA);
  private api = inject(Api);
  private fb = inject(FormBuilder);
  private ref = inject(MatDialogRef<HandoverDialog, Handover>);
  protected maxDate = dateFromIso(todayIso());
  protected busy = signal(false);
  protected error = signal<string | null>(null);

  private all = signal<Colleague[]>([]);
  protected from = computed(() => this.all().find((c) => c.id === this.data.fromColleagueId));
  /** Everyone who can take a part: active colleagues and "Me", plus anyone already on this handover. */
  protected people = computed(() => {
    const keep = new Set((this.data.handover?.parts ?? []).map((p) => p.colleagueId));
    return this.all().filter((c) => c.id !== this.data.fromColleagueId && (!c.archived || keep.has(c.id)));
  });
  /** What can be handed over: the current balance, plus this handover's own total when editing it. */
  protected available = computed(() => round2((this.from()?.totals.balance ?? 0) + (this.data.handover?.total ?? 0)));

  protected parts = new FormArray<PartForm>([]);
  protected form = this.fb.group({
    parts: this.parts,
    handedOn: [dateFromIso(this.data.handover?.handedOn ?? todayIso()), Validators.required],
    note: [this.data.handover?.note ?? ''],
  });
  private partsValue = toSignal(this.parts.valueChanges, { initialValue: this.parts.value });
  protected total = computed(() => round2(this.partsValue().reduce((s, p) => s + (Number(p.amount) || 0), 0)));
  protected rest = computed(() => round2(this.available() - this.total()));
  protected over = computed(() => this.total() > this.available() + 0.001);

  constructor() {
    const existing = this.data.handover?.parts ?? [];
    if (existing.length) {
      existing.forEach((p) => this.parts.push(this.row(p.colleagueId, p.amount)));
    } else {
      this.parts.push(this.row());
      this.parts.push(this.row());
    }
    this.api.colleagues(true).subscribe({
      next: (list) => {
        this.all.set(list);
        // Fewer people than starting rows: drop the spare empty row.
        if (!existing.length && this.people().length < 2) this.parts.removeAt(1);
      },
      error: (e) => this.error.set(errorMessage(e)),
    });
  }

  private row(colleagueId: number | null = null, amount: number | null = null): PartForm {
    return this.fb.group({
      colleagueId: this.fb.control<number | null>(colleagueId, Validators.required),
      amount: this.fb.control<number | null>(amount, [Validators.required, Validators.min(0.01)]),
    });
  }

  /** The people a row can pick: anyone not already picked in another row. */
  protected options(i: number): Colleague[] {
    const taken = new Set(this.partsValue().filter((_, j) => j !== i).map((p) => p.colleagueId));
    return this.people().filter((c) => !taken.has(c.id));
  }

  addRow(): void { this.parts.push(this.row()); }

  removeRow(i: number): void { this.parts.removeAt(i); }

  /** Divides what's owed evenly over the rows, paisa-exact: leftover paisa go to the first rows. */
  splitEqually(): void {
    const n = this.parts.length;
    const paisa = Math.round(this.available() * 100);
    const base = Math.floor(paisa / n);
    this.parts.controls.forEach((c, i) => c.controls.amount.setValue((base + (i < paisa - base * n ? 1 : 0)) / 100));
  }

  save(): void {
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    if (this.over()) return;
    const v = this.form.getRawValue();
    const body = {
      fromColleagueId: this.data.fromColleagueId,
      handedOn: isoFromPicker(v.handedOn!),
      note: v.note || null,
      parts: this.parts.getRawValue().map((p) => ({ colleagueId: p.colleagueId!, amount: Number(p.amount) })),
    };
    this.busy.set(true);
    const req = this.data.handover ? this.api.updateHandover(this.data.handover.id, body) : this.api.createHandover(body);
    req.subscribe({
      next: (h) => this.ref.close(h),
      error: (e) => { this.busy.set(false); this.error.set(errorMessage(e)); },
    });
  }
}

function round2(v: number): number {
  return Math.round(v * 100) / 100;
}

export function openHandoverDialog(dialog: MatDialog, data: HandoverDialogData): Observable<Handover | undefined> {
  return dialog.open(HandoverDialog, { data, width: '560px', maxWidth: '94vw', autoFocus: 'first-tabbable' }).afterClosed();
}

/** "Rs. 90.00 of Hari's tab moved to Ram and Shyam." */
export function handoverToast(h: Handover): string {
  const names = h.parts.map((p) => (p.self ? 'you' : p.name));
  const who = names.length > 1 ? `${names.slice(0, -1).join(', ')} and ${names[names.length - 1]}` : names[0];
  return `${rs(h.total)} of ${h.fromName}’s tab moved to ${who}.`;
}
