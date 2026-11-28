import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialog, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSlideToggleModule } from '@angular/material/slide-toggle';
import { Observable } from 'rxjs';
import { Api } from '../core/api.service';
import { errorMessage } from '../core/format';
import { Colleague } from '../core/models';

@Component({
  standalone: true,
  imports: [ReactiveFormsModule, MatDialogModule, MatButtonModule, MatFormFieldModule, MatInputModule, MatSlideToggleModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <h2 mat-dialog-title>{{ data ? (data.self ? 'Your notes' : 'Edit ' + data.name) : 'Add a colleague' }}</h2>
    <mat-dialog-content>
      <form [formGroup]="form" (ngSubmit)="save()" id="colleague-form" class="f">
        @if (!data?.self) {
          <mat-form-field>
            <mat-label>Name</mat-label>
            <input matInput formControlName="name" maxlength="120" required cdkFocusInitial>
            @if (form.controls.name.invalid) { <mat-error>Give them a name</mat-error> }
          </mat-form-field>
        }
        <mat-form-field>
          <mat-label>Notes (optional)</mat-label>
          <textarea matInput formControlName="notes" rows="2" maxlength="1000" placeholder="e.g. vegetarian, pays at month end"></textarea>
        </mat-form-field>
        @if (!data?.self) {
          <mat-slide-toggle formControlName="regular">Regular · ticked in by default when recording a lunch</mat-slide-toggle>
        }
        @if (error()) { <p class="err" role="alert">{{ error() }}</p> }
      </form>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close type="button">Cancel</button>
      <button mat-flat-button type="submit" form="colleague-form" [disabled]="busy()">{{ data ? 'Save' : 'Add colleague' }}</button>
    </mat-dialog-actions>
  `,
  styles: `.f { display: grid; gap: 4px; padding-top: 6px; } mat-slide-toggle { margin: 4px 0 8px; } .err { color: var(--danger); font-size: var(--t-sm); }`,
})
export class ColleagueDialog {
  protected data = inject<Colleague | null>(MAT_DIALOG_DATA);
  private api = inject(Api);
  private ref = inject(MatDialogRef<ColleagueDialog, Colleague>);
  protected busy = signal(false);
  protected error = signal<string | null>(null);
  protected form = inject(FormBuilder).nonNullable.group({
    name: [this.data?.name ?? '', Validators.required],
    notes: [this.data?.notes ?? ''],
    regular: [this.data?.regular ?? true],
  });

  save(): void {
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    const v = this.form.getRawValue();
    const body = { name: this.data?.self ? this.data.name : v.name, notes: v.notes || null, regular: v.regular };
    this.busy.set(true);
    const req = this.data ? this.api.updateColleague(this.data.id, body) : this.api.createColleague(body);
    req.subscribe({ next: (c) => this.ref.close(c), error: (e) => { this.busy.set(false); this.error.set(errorMessage(e)); } });
  }
}

export function openColleagueDialog(dialog: MatDialog, colleague: Colleague | null = null): Observable<Colleague | undefined> {
  return dialog.open(ColleagueDialog, { data: colleague, width: '480px', maxWidth: '94vw' }).afterClosed();
}
