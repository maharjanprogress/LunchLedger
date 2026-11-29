import { ChangeDetectionStrategy, Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatTooltipModule } from '@angular/material/tooltip';
import { MatSlideToggleModule } from '@angular/material/slide-toggle';
import { Router, RouterLink } from '@angular/router';
import { Api } from '../../core/api.service';
import { plural, rs } from '../../core/format';
import { FoodItem, RestaurantDetail } from '../../core/models';
import { Toast } from '../../core/toast.service';
import { confirm } from '../../shared/confirm.dialog';
import { EmptyComponent } from '../../shared/empty.component';
import { RsPipe } from '../../shared/pipes';
import { openRestaurantDialog } from './restaurant.dialog';

@Component({
  standalone: true,
  imports: [FormsModule, RouterLink, MatButtonModule, MatIconModule, MatMenuModule, MatProgressSpinnerModule, MatTooltipModule, MatSlideToggleModule, EmptyComponent, RsPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page">
      <a mat-button routerLink="/restaurants" class="back"><mat-icon>arrow_back</mat-icon>Restaurants</a>
      @if (r(); as rest) {
        <header class="page-head">
          <div>
            <h1>{{ rest.name }}@if (rest.archived) { <span class="tag">archived</span> }</h1>
            <p class="sub">{{ rest.location || 'No area set' }}@if (rest.phone) { · <a [href]="'tel:' + rest.phone">{{ rest.phone }}</a> } · {{ plural(activeItems().length, 'item') }} on the menu</p>
          </div>
          <div class="actions">
            <button mat-stroked-button (click)="edit(rest)"><mat-icon>edit</mat-icon>Edit details</button>
            <button mat-icon-button [matMenuTriggerFor]="more" aria-label="More actions"><mat-icon>more_vert</mat-icon></button>
            <mat-menu #more="matMenu">
              @if (rest.archived) {
                <button mat-menu-item (click)="setArchived(rest, false)"><mat-icon>unarchive</mat-icon>Restore</button>
              } @else {
                <button mat-menu-item (click)="remove(rest)"><mat-icon>archive</mat-icon>Remove restaurant</button>
              }
            </mat-menu>
          </div>
        </header>

        <section class="sheet">
          <div class="sheet-head"><h2>Menu</h2><span class="small muted">Price changes only affect new lunches.</span></div>
          <form class="add" (ngSubmit)="addItem(rest)">
            <input name="n" [(ngModel)]="newName" placeholder="New item, e.g. Buff momo" aria-label="New item name" maxlength="120">
            <input name="p" [(ngModel)]="newPrice" type="number" inputmode="decimal" min="0" step="0.01" placeholder="Price (Rs.)" aria-label="New item price">
            <button mat-flat-button type="submit" [disabled]="!newName.trim() || newPrice === null">Add item</button>
          </form>
          @if (rest.items.length) {
            <ul class="items">
              @for (i of sorted(); track i.id) {
                <li [class.off]="i.archived">
                  <input class="nm" [value]="i.name" (change)="rename(rest, i, $any($event.target).value)" [attr.aria-label]="'Name of ' + i.name" maxlength="120">
                  <label class="pr"><span>Rs.</span><input type="number" inputmode="decimal" min="0" step="0.01" [value]="i.price.toFixed(2)" (change)="reprice(rest, i, $any($event.target).value)" [attr.aria-label]="'Price of ' + i.name"></label>
                  <mat-slide-toggle class="on-menu" [checked]="!i.archived" (change)="toggleItem(rest, i)" [attr.aria-label]="i.name + ' on menu'">On menu</mat-slide-toggle>
                  <button mat-icon-button (click)="deleteItem(rest, i)" matTooltip="Delete item" [attr.aria-label]="'Delete ' + i.name"><mat-icon>delete</mat-icon></button>
                </li>
              }
            </ul>
          } @else {
            <ll-empty icon="restaurant_menu" title="The menu is empty" text="Add items with their prices above." />
          }
        </section>
      } @else {
        <div class="loading"><mat-spinner diameter="32" /></div>
      }
    </div>
  `,
  styles: `
    .back { margin: -8px 0 8px -12px; }
    .tag { font-size: var(--t-sm); font-weight: 500; color: var(--ink-3); border: 1px solid var(--rule); border-radius: 6px; padding: 0 8px; margin-left: 10px; vertical-align: middle; }
    .add { display: grid; grid-template-columns: minmax(0, 1fr) 150px auto; gap: 8px; padding: 14px 20px; border-bottom: 1px solid var(--rule); }
    input { height: 40px; border: 1px solid var(--rule); border-radius: 8px; padding: 0 10px; font: inherit; background: var(--paper); color: var(--ink); min-width: 0; }
    input:focus { outline: 2px solid var(--ballpoint); outline-offset: -1px; border-color: transparent; }
    .items { list-style: none; margin: 0; padding: 4px 8px 8px 20px; }
    .items li { display: grid; grid-template-columns: minmax(0, 1fr) 150px auto 40px; gap: 8px; align-items: center; padding: 6px 0; border-bottom: 1px solid var(--rule-soft); }
    .items li:last-child { border-bottom: 0; }
    .items .nm { border-color: transparent; background: transparent; font-weight: 500; }
    .items .nm:hover { border-color: var(--rule); }
    .pr { display: flex; align-items: center; gap: 6px; color: var(--ink-3); font-size: var(--t-sm); }
    .pr input { width: 100%; text-align: right; color: var(--ballpoint); font-weight: 600; font-variant-numeric: tabular-nums; }
    .items li.off .nm, .items li.off .pr input { color: var(--ink-3); }
    .on-menu { margin: 0 8px; font-size: var(--t-sm); }
    @media (max-width: 560px) {
      .add { grid-template-columns: minmax(0, 1fr) 110px; } .add button { grid-column: 1 / -1; }
      .items { padding-left: 12px; } .items li { grid-template-columns: minmax(0, 1fr) 100px auto; } .items li button:last-child { display: none; }
    }
  `,
})
export class RestaurantDetailPage implements OnInit {
  private api = inject(Api);
  private dialog = inject(MatDialog);
  private toast = inject(Toast);
  private router = inject(Router);
  protected plural = plural;
  readonly id = input.required<string>();
  protected r = signal<RestaurantDetail | null>(null);
  protected newName = '';
  protected newPrice: number | null = null;
  protected activeItems = computed(() => (this.r()?.items ?? []).filter((i) => !i.archived));
  protected sorted = computed(() => [...(this.r()?.items ?? [])].sort((a, b) => Number(a.archived) - Number(b.archived) || a.name.localeCompare(b.name)));

  ngOnInit(): void { this.load(); }

  load(): void {
    this.api.restaurant(+this.id()).subscribe({ next: (r) => this.r.set(r), error: (e) => { this.toast.error(e); this.router.navigateByUrl('/restaurants'); } });
  }

  edit(rest: RestaurantDetail): void {
    openRestaurantDialog(this.dialog, rest).subscribe((r) => r && this.r.set(r));
  }

  addItem(rest: RestaurantDetail): void {
    const name = this.newName.trim();
    if (!name || this.newPrice === null) return;
    this.api.addItem(rest.id, { name, price: Number(this.newPrice) }).subscribe({
      next: (f) => { this.patchItems([...rest.items, f]); this.newName = ''; this.newPrice = null; this.toast.ok(`${f.name} added at ${rs(f.price)}.`); },
      error: (e) => this.toast.error(e),
    });
  }

  rename(rest: RestaurantDetail, i: FoodItem, name: string): void {
    if (!name.trim() || name.trim() === i.name) return;
    this.save(rest, i, { name: name.trim(), price: i.price, archived: i.archived });
  }

  reprice(rest: RestaurantDetail, i: FoodItem, value: string): void {
    const price = Number(value);
    if (value === '' || Number.isNaN(price) || price < 0 || price === i.price) return;
    this.save(rest, i, { name: i.name, price, archived: i.archived }, `${i.name} is now ${rs(price)}. Past lunches keep the old price.`);
  }

  toggleItem(rest: RestaurantDetail, i: FoodItem): void {
    this.save(rest, i, { name: i.name, price: i.price, archived: !i.archived });
  }

  deleteItem(rest: RestaurantDetail, i: FoodItem): void {
    this.api.deleteItem(rest.id, i.id).subscribe({
      next: () => { this.patchItems(rest.items.filter((x) => x.id !== i.id)); this.toast.ok(`${i.name} deleted. Past lunches still show it.`); },
      error: (e) => this.toast.error(e),
    });
  }

  remove(rest: RestaurantDetail): void {
    confirm(this.dialog, {
      title: `Remove ${rest.name}?`,
      message: 'If it has lunches it is archived (history kept); otherwise it is deleted.',
      confirm: 'Remove', danger: true,
    }).subscribe((ok) => {
      if (!ok) return;
      this.api.removeRestaurant(rest.id).subscribe({
        next: () => { this.toast.ok(`${rest.name} removed.`); this.router.navigateByUrl('/restaurants'); },
        error: (e) => this.toast.error(e),
      });
    });
  }

  setArchived(rest: RestaurantDetail, archived: boolean): void {
    this.api.updateRestaurant(rest.id, { name: rest.name, location: rest.location, phone: rest.phone, notes: rest.notes, archived }).subscribe({
      next: (r) => { this.r.set(r); this.toast.ok(`${r.name} restored.`); },
      error: (e) => this.toast.error(e),
    });
  }

  private save(rest: RestaurantDetail, i: FoodItem, body: { name: string; price: number; archived: boolean }, msg?: string): void {
    this.api.updateItem(rest.id, i.id, body).subscribe({
      next: (f) => { this.patchItems(rest.items.map((x) => (x.id === f.id ? f : x))); if (msg) this.toast.ok(msg); },
      error: (e) => { this.toast.error(e); this.load(); },
    });
  }

  private patchItems(items: FoodItem[]): void {
    this.r.update((r) => (r ? { ...r, items } : r));
  }
}
