import { ChangeDetectionStrategy, Component, inject, signal } from '@angular/core';
import { FormArray, FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialog, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { Observable } from 'rxjs';
import { Api } from '../../core/api.service';
import { errorMessage } from '../../core/format';
import { RestaurantDetail } from '../../core/models';

/** Add a restaurant (optionally with a few menu items), or edit its details. */
@Component({
  standalone: true,
  imports: [ReactiveFormsModule, MatDialogModule, MatButtonModule, MatFormFieldModule, MatIconModule, MatInputModule],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <h2 mat-dialog-title>{{ data ? 'Edit ' + data.name : 'Add a restaurant' }}</h2>
    <mat-dialog-content>
      <form [formGroup]="form" (ngSubmit)="save()" id="restaurant-form" class="f">
        <mat-form-field class="full">
          <mat-label>Name</mat-label>
          <input matInput formControlName="name" maxlength="120" required placeholder="e.g. Momo Hut">
          @if (form.controls.name.invalid) { <mat-error>Give it a name</mat-error> }
        </mat-form-field>
        <mat-form-field>
          <mat-label>Area (optional)</mat-label>
          <input matInput formControlName="location" maxlength="255" placeholder="e.g. Thamel">
        </mat-form-field>
        <mat-form-field>
          <mat-label>Phone (optional)</mat-label>
          <input matInput formControlName="phone" maxlength="40" inputmode="tel">
        </mat-form-field>
        @if (!data) {
          <div class="full items" formArrayName="items">
            <p class="lab">Menu items (you can add more later)</p>
            @for (row of items.controls; track $index; let i = $index) {
              <div class="item" [formGroupName]="i">
                <input formControlName="name" placeholder="Item, e.g. Chicken momo" [attr.aria-label]="'Item ' + (i + 1) + ' name'" maxlength="120">
                <input formControlName="price" type="number" inputmode="decimal" min="0" step="0.01" placeholder="Price" [attr.aria-label]="'Item ' + (i + 1) + ' price'">
                <button mat-icon-button type="button" (click)="items.removeAt(i)" [attr.aria-label]="'Remove item ' + (i + 1)"><mat-icon>close</mat-icon></button>
              </div>
            }
            <button mat-button type="button" (click)="addRow()"><mat-icon>add</mat-icon>Another item</button>
          </div>
        }
        @if (error()) { <p class="full err" role="alert">{{ error() }}</p> }
      </form>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close type="button">Cancel</button>
      <button mat-flat-button type="submit" form="restaurant-form" [disabled]="busy()">{{ data ? 'Save' : 'Add restaurant' }}</button>
    </mat-dialog-actions>
  `,
  styles: `
    .f { display: grid; grid-template-columns: 1fr 1fr; gap: 4px 12px; padding-top: 6px; }
    .full { grid-column: 1 / -1; }
    .lab { font-size: var(--t-sm); color: var(--ink-2); margin-bottom: 6px; }
    .items { display: grid; gap: 6px; justify-items: start; }
    .item { display: grid; grid-template-columns: minmax(0, 1fr) 110px 40px; gap: 8px; width: 100%; }
    .item input { height: 40px; border: 1px solid var(--rule); border-radius: 8px; padding: 0 10px; font: inherit; background: var(--paper); color: var(--ink); min-width: 0; }
    .item input:focus { outline: 2px solid var(--ballpoint); outline-offset: -1px; border-color: transparent; }
    .err { color: var(--danger); font-size: var(--t-sm); }
    @media (max-width: 520px) { .f { grid-template-columns: 1fr; } }
  `,
})
export class RestaurantDialog {
  protected data = inject<RestaurantDetail | null>(MAT_DIALOG_DATA);
  private api = inject(Api);
  private ref = inject(MatDialogRef<RestaurantDialog, RestaurantDetail>);
  private fb = inject(FormBuilder);
  protected busy = signal(false);
  protected error = signal<string | null>(null);
  protected form = this.fb.group({
    name: [this.data?.name ?? '', Validators.required],
    location: [this.data?.location ?? ''],
    phone: [this.data?.phone ?? ''],
    items: this.fb.array([this.row(), this.row()]),
  });
  protected get items(): FormArray { return this.form.controls.items; }

  private row() {
    return this.fb.group({ name: [''], price: [null as number | null] });
  }

  addRow(): void { this.items.push(this.row()); }

  save(): void {
    if (this.form.invalid) { this.form.markAllAsTouched(); return; }
    const v = this.form.getRawValue();
    const items = (v.items ?? [])
      .filter((i) => i.name?.trim() && i.price !== null && i.price !== undefined && `${i.price}` !== '')
      .map((i) => ({ name: i.name!.trim(), price: Number(i.price) }));
    const body = { name: v.name!.trim(), location: v.location || null, phone: v.phone || null, notes: this.data?.notes ?? null, items: this.data ? undefined : items };
    this.busy.set(true);
    const req = this.data ? this.api.updateRestaurant(this.data.id, body) : this.api.createRestaurant(body);
    req.subscribe({ next: (r) => this.ref.close(r), error: (e) => { this.busy.set(false); this.error.set(errorMessage(e)); } });
  }
}

export function openRestaurantDialog(dialog: MatDialog, r: RestaurantDetail | null = null): Observable<RestaurantDetail | undefined> {
  return dialog.open(RestaurantDialog, { data: r, width: '560px', maxWidth: '94vw' }).afterClosed();
}
