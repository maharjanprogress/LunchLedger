import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSlideToggleModule } from '@angular/material/slide-toggle';
import { Router, RouterLink } from '@angular/router';
import { Api } from '../../core/api.service';
import { plural } from '../../core/format';
import { RestaurantSummary } from '../../core/models';
import { Toast } from '../../core/toast.service';
import { EmptyComponent } from '../../shared/empty.component';
import { openRestaurantDialog } from './restaurant.dialog';

@Component({
  standalone: true,
  imports: [RouterLink, MatButtonModule, MatIconModule, MatProgressSpinnerModule, MatSlideToggleModule, EmptyComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="page">
      <header class="page-head">
        <div><h1>Restaurants</h1><p class="sub">Save each place's menu once, then just tap items at lunch.</p></div>
        <button mat-flat-button (click)="add()"><mat-icon>add_business</mat-icon>Add restaurant</button>
      </header>
      @if (list(); as all) {
        @if (archivedCount() > 0) {
          <div class="toolbar"><mat-slide-toggle [checked]="showArchived()" (change)="showArchived.set($event.checked)">Show archived ({{ archivedCount() }})</mat-slide-toggle></div>
        }
        @if (visible().length) {
          <section class="sheet">
            @for (r of visible(); track r.id) {
              <a class="row" [routerLink]="['/restaurants', r.id]" [class.archived]="r.archived">
                <span class="ic"><mat-icon>storefront</mat-icon></span>
                <span class="main"><b>{{ r.name }}</b><span>{{ r.location || 'No area set' }}@if (r.phone) { · {{ r.phone }} }@if (r.archived) { · archived }</span></span>
                <span class="count">{{ plural(r.itemCount, 'item') }}</span>
                <mat-icon class="chev" aria-hidden="true">chevron_right</mat-icon>
              </a>
            }
          </section>
        } @else {
          <section class="sheet">
            <ll-empty icon="storefront" title="No restaurants yet" text="Add the places you usually go, with their prices.">
              <button mat-stroked-button (click)="add()">Add your first restaurant</button>
            </ll-empty>
          </section>
        }
      } @else {
        <div class="loading"><mat-spinner diameter="32" /></div>
      }
    </div>
  `,
  styles: `
    .row { display: grid; grid-template-columns: 40px minmax(0, 1fr) auto 24px; gap: 14px; align-items: center; padding: 12px 12px 12px 18px; border-bottom: 1px solid var(--rule-soft); color: inherit; text-decoration: none; }
    .row:last-child { border-bottom: 0; }
    .row:hover { background: var(--paper-2); }
    .row.archived { color: var(--ink-3); }
    .ic { width: 40px; height: 40px; border-radius: 10px; display: grid; place-items: center; background: var(--ballpoint-soft); color: var(--ballpoint); }
    .main { display: grid; min-width: 0; } .main b { font-weight: 600; } .main span { font-size: var(--t-sm); color: var(--ink-2); }
    .count { font-size: var(--t-sm); color: var(--ink-2); font-variant-numeric: tabular-nums; }
    .chev { color: var(--ink-3); }
  `,
})
export class RestaurantsPage {
  private api = inject(Api);
  private dialog = inject(MatDialog);
  private toast = inject(Toast);
  private router = inject(Router);
  protected plural = plural;
  protected list = signal<RestaurantSummary[] | null>(null);
  protected showArchived = signal(false);
  protected archivedCount = computed(() => (this.list() ?? []).filter((r) => r.archived).length);
  protected visible = computed(() => (this.list() ?? []).filter((r) => this.showArchived() || !r.archived));

  constructor() { this.load(); }

  load(): void {
    this.api.restaurants().subscribe({ next: (r) => this.list.set(r), error: (e) => { this.list.set([]); this.toast.error(e); } });
  }

  add(): void {
    openRestaurantDialog(this.dialog).subscribe((r) => {
      if (!r) return;
      this.toast.ok(`${r.name} added with ${plural(r.items.length, 'menu item')}.`);
      this.router.navigate(['/restaurants', r.id]);
    });
  }
}
