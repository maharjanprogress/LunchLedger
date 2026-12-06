import { ChangeDetectionStrategy, Component, OnInit, computed, inject, input, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatDatepickerModule } from '@angular/material/datepicker';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { MatTooltipModule } from '@angular/material/tooltip';
import { Router, RouterLink } from '@angular/router';
import { forkJoin, of } from 'rxjs';
import { Api } from '../../core/api.service';
import { dateFromIso, isoFromPicker, plural, rs, todayIso } from '../../core/format';
import { Colleague, FoodItem, LunchDetail, LunchHandoverRequest, RestaurantDetail, RestaurantSummary } from '../../core/models';
import { RefreshService } from '../../core/refresh.service';
import { Toast } from '../../core/toast.service';
import { AvatarComponent } from '../../shared/avatar.component';
import { openColleagueDialog } from '../../shared/colleague.dialog';
import { confirm } from '../../shared/confirm.dialog';
import { RsPipe } from '../../shared/pipes';
import { openRestaurantDialog } from '../restaurants/restaurant.dialog';

interface Line { key: number; foodItemId: number | null; itemName: string; unitPrice: number; quantity: number; }
interface Person { id: number; name: string; self: boolean; archived: boolean; regular: boolean; }
/** One person taking over part of someone's share on this lunch. */
interface Take { key: number; colleagueId: number | null; amount: number | null; }

let keySeq = 1;

@Component({
  standalone: true,
  imports: [FormsModule, RouterLink, MatButtonModule, MatCheckboxModule, MatDatepickerModule, MatFormFieldModule, MatIconModule, MatInputModule, MatProgressSpinnerModule, MatSelectModule, MatTooltipModule, AvatarComponent, RsPipe],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './lunch-editor.page.html',
  styleUrl: './lunch-editor.page.scss',
})
export class LunchEditorPage implements OnInit {
  private api = inject(Api);
  private dialog = inject(MatDialog);
  private toast = inject(Toast);
  private router = inject(Router);
  private refresh = inject(RefreshService);
  protected plural = plural;

  readonly id = input<string | undefined>(undefined);
  protected editing = computed(() => !!this.id());

  protected ready = signal(false);
  protected saving = signal(false);
  protected date = signal<Date>(dateFromIso(todayIso()));
  protected maxDate = dateFromIso(todayIso());
  protected note = signal('');
  protected restaurants = signal<RestaurantSummary[]>([]);
  protected restaurantId = signal<number | null>(null);
  protected menu = signal<RestaurantDetail | null>(null);
  protected people = signal<Person[]>([]);
  protected included = signal<number[]>([]);
  protected lines = signal<Record<number, Line[]>>({});
  /** Per giver: who takes over how much of their share. */
  protected takes = signal<Record<number, Take[]>>({});
  protected active = signal<number | null>(null);
  protected menuQuery = signal('');
  protected custom = { name: '', price: null as number | null, saveToMenu: true };

  private originalColleagues = new Set<number>();
  private originalTakers = new Set<number>();

  protected activeMenu = computed<FoodItem[]>(() => {
    const q = this.menuQuery().trim().toLowerCase();
    return (this.menu()?.items ?? []).filter((i) => !i.archived && (!q || i.name.toLowerCase().includes(q)));
  });
  protected includedPeople = computed(() => {
    const ids = this.included();
    return this.people().filter((p) => ids.includes(p.id)).sort((a, b) => ids.indexOf(a.id) - ids.indexOf(b.id));
  });
  protected pickable = computed(() => this.people().filter((p) => !p.archived || this.originalColleagues.has(p.id)));
  protected total = computed(() => Object.values(this.lines()).flat().reduce((s, l) => s + l.unitPrice * l.quantity, 0));
  protected withItems = computed(() => this.includedPeople().filter((p) => (this.lines()[p.id] ?? []).length > 0).length);
  protected lineCount = computed(() => Object.values(this.lines()).flat().length);

  ngOnInit(): void {
    const lunch$ = this.id() ? this.api.lunch(+this.id()!) : of(null);
    forkJoin({ r: this.api.restaurants(), c: this.api.colleagues(true), l: lunch$ }).subscribe({
      next: ({ r, c, l }) => {
        this.restaurants.set(r.filter((x) => !x.archived || x.id === l?.restaurantId));
        this.people.set(c.map((x) => ({ id: x.id, name: x.self ? 'Me' : x.name, self: x.self, archived: x.archived, regular: x.regular })));
        if (l) this.loadExisting(l);
        else this.startNew(c, r);
        this.ready.set(true);
      },
      error: (e) => { this.toast.error(e); this.router.navigateByUrl('/lunches'); },
    });
  }

  private startNew(c: Colleague[], r: RestaurantSummary[]): void {
    const me = c.find((x) => x.self);
    const regulars = c.filter((x) => !x.self && x.regular && !x.archived).map((x) => x.id);
    this.included.set([...(me ? [me.id] : []), ...regulars]);
    this.active.set(me?.id ?? null);
    const active = r.filter((x) => !x.archived);
    if (active.length === 1) this.selectRestaurant(active[0].id);
  }

  private loadExisting(l: LunchDetail): void {
    this.date.set(dateFromIso(l.lunchDate));
    this.note.set(l.note ?? '');
    const map: Record<number, Line[]> = {};
    for (const p of l.participants) {
      this.originalColleagues.add(p.colleagueId);
      map[p.colleagueId] = p.items.map((i) => ({ key: keySeq++, foodItemId: i.foodItemId ?? null, itemName: i.itemName, unitPrice: i.unitPrice, quantity: i.quantity }));
    }
    this.lines.set(map);
    const takes: Record<number, Take[]> = {};
    for (const h of l.handovers ?? []) {
      takes[h.fromColleagueId] = h.parts.map((t) => {
        this.originalTakers.add(t.colleagueId);
        return { key: keySeq++, colleagueId: t.colleagueId, amount: t.amount };
      });
    }
    this.takes.set(takes);
    this.included.set(l.participants.map((p) => p.colleagueId));
    this.active.set(l.participants[0]?.colleagueId ?? null);
    this.restaurantId.set(l.restaurantId);
    this.api.restaurant(l.restaurantId).subscribe((m) => this.menu.set(m));
  }

  onRestaurantChange(id: number): void {
    const menuLines = Object.values(this.lines()).flat().filter((l) => l.foodItemId !== null).length;
    if (menuLines === 0 || id === this.restaurantId()) { this.selectRestaurant(id); return; }
    const prev = this.restaurantId();
    confirm(this.dialog, {
      title: 'Switch restaurant?',
      message: `The ${plural(menuLines, 'menu item')} you've added belong to the other menu and will be removed. Custom items stay.`,
      confirm: 'Switch',
    }).subscribe((ok) => {
      if (!ok) { this.restaurantId.set(null); queueMicrotask(() => this.restaurantId.set(prev)); return; }
      const next: Record<number, Line[]> = {};
      for (const [k, v] of Object.entries(this.lines())) next[+k] = v.filter((l) => l.foodItemId === null);
      this.lines.set(next);
      this.selectRestaurant(id);
    });
  }

  private selectRestaurant(id: number): void {
    this.restaurantId.set(id);
    this.menu.set(null);
    this.menuQuery.set('');
    this.api.restaurant(id).subscribe((m) => this.menu.set(m));
  }

  newRestaurant(): void {
    openRestaurantDialog(this.dialog).subscribe((r) => {
      if (!r) return;
      this.restaurants.update((list) => [...list, { id: r.id, name: r.name, location: r.location, phone: r.phone, archived: false, itemCount: r.items.length }]);
      this.onRestaurantChange(r.id);
    });
  }

  newColleague(): void {
    openColleagueDialog(this.dialog).subscribe((c) => {
      if (!c) return;
      this.people.update((list) => [...list, { id: c.id, name: c.name, self: false, archived: false, regular: c.regular }]);
      this.toggle(c.id, true);
    });
  }

  toggle(id: number, on = !this.included().includes(id)): void {
    if (on) {
      if (!this.included().includes(id)) this.included.update((l) => [...l, id]);
      this.active.set(id);
    } else {
      this.included.update((l) => l.filter((x) => x !== id));
      this.lines.update((m) => { const n = { ...m }; delete n[id]; return n; });
      this.takes.update((m) => { const n = { ...m }; delete n[id]; return n; });
      if (this.active() === id) this.active.set(this.included()[0] ?? null);
    }
  }

  isIn(id: number): boolean {
    return this.included().includes(id);
  }

  personLines(id: number): Line[] {
    return this.lines()[id] ?? [];
  }

  subtotal(id: number): number {
    return this.personLines(id).reduce((s, l) => s + l.unitPrice * l.quantity, 0);
  }

  qtyOf(personId: number, foodId: number): number {
    return this.personLines(personId).filter((l) => l.foodItemId === foodId).reduce((s, l) => s + l.quantity, 0);
  }

  /** Tap a menu item: add it to the active person, or bump the quantity if they already have it. */
  tapItem(item: FoodItem): void {
    const pid = this.active();
    if (pid === null) return;
    const list = [...this.personLines(pid)];
    const idx = list.findIndex((l) => l.foodItemId === item.id && l.unitPrice === item.price);
    if (idx >= 0) list[idx] = { ...list[idx], quantity: list[idx].quantity + 1 };
    else list.push({ key: keySeq++, foodItemId: item.id, itemName: item.name, unitPrice: item.price, quantity: 1 });
    this.lines.update((m) => ({ ...m, [pid]: list }));
  }

  addCustom(): void {
    const pid = this.active();
    const name = this.custom.name.trim();
    const price = Number(this.custom.price);
    if (pid === null || !name || !(price >= 0) || this.custom.price === null) return;
    const rid = this.restaurantId();
    const push = (foodItemId: number | null) => {
      this.lines.update((m) => ({ ...m, [pid]: [...(m[pid] ?? []), { key: keySeq++, foodItemId, itemName: name, unitPrice: Math.round(price * 100) / 100, quantity: 1 }] }));
      this.custom = { name: '', price: null, saveToMenu: this.custom.saveToMenu };
    };
    if (this.custom.saveToMenu && rid) {
      this.api.addItem(rid, { name, price }).subscribe({
        next: (f) => { this.menu.update((m) => (m ? { ...m, items: [...m.items, f].sort((a, b) => a.name.localeCompare(b.name)) } : m)); push(f.id); },
        error: (e) => this.toast.error(e),
      });
    } else {
      push(null);
    }
  }

  setQty(pid: number, key: number, delta: number): void {
    this.lines.update((m) => ({
      ...m,
      [pid]: (m[pid] ?? []).map((l) => (l.key === key ? { ...l, quantity: l.quantity + delta } : l)).filter((l) => l.quantity > 0),
    }));
  }

  setPrice(pid: number, key: number, value: string): void {
    const price = Math.max(0, Math.round(Number(value) * 100) / 100);
    if (Number.isNaN(price)) return;
    this.lines.update((m) => ({ ...m, [pid]: (m[pid] ?? []).map((l) => (l.key === key ? { ...l, unitPrice: price } : l)) }));
  }

  removeLine(pid: number, key: number): void {
    this.lines.update((m) => ({ ...m, [pid]: (m[pid] ?? []).filter((l) => l.key !== key) }));
  }

  takesOf(giverId: number): Take[] {
    return this.takes()[giverId] ?? [];
  }

  handedOver(giverId: number): number {
    return Math.round(this.takesOf(giverId).reduce((s, t) => s + (t.amount ?? 0), 0) * 100) / 100;
  }

  /** Anyone active (or already taking a part here) except the giver and people already picked in another row. */
  takerOptions(giverId: number, key: number): Person[] {
    const taken = new Set(this.takesOf(giverId).filter((t) => t.key !== key).map((t) => t.colleagueId));
    return this.people()
      .filter((p) => p.id !== giverId && !taken.has(p.id) && (!p.archived || this.originalTakers.has(p.id)))
      .sort((a, b) => Number(b.self) - Number(a.self) || a.name.localeCompare(b.name));
  }

  addTake(giverId: number): void {
    this.takes.update((m) => ({ ...m, [giverId]: [...(m[giverId] ?? []), { key: keySeq++, colleagueId: null, amount: null }] }));
  }

  removeTake(giverId: number, key: number): void {
    this.takes.update((m) => ({ ...m, [giverId]: (m[giverId] ?? []).filter((t) => t.key !== key) }));
  }

  setTaker(giverId: number, key: number, value: string): void {
    const id = Number(value);
    this.takes.update((m) => ({ ...m, [giverId]: (m[giverId] ?? []).map((t) => (t.key === key ? { ...t, colleagueId: id || null } : t)) }));
  }

  setTakeAmount(giverId: number, key: number, value: string): void {
    const amount = value === '' ? null : Math.max(0, Math.round(Number(value) * 100) / 100);
    if (amount !== null && Number.isNaN(amount)) return;
    this.takes.update((m) => ({ ...m, [giverId]: (m[giverId] ?? []).map((t) => (t.key === key ? { ...t, amount } : t)) }));
  }

  /** The giver and everyone taking a part pay the same; the giver keeps any leftover paisa. */
  splitEvenly(giverId: number): void {
    const rows = this.takesOf(giverId);
    if (!rows.length) return;
    const each = Math.floor((this.subtotal(giverId) * 100) / (rows.length + 1)) / 100;
    this.takes.update((m) => ({ ...m, [giverId]: rows.map((t) => ({ ...t, amount: each })) }));
  }

  /** The handovers to send, or an error to show. Rows left completely empty are ignored. */
  private handoverRequests(): { handovers: LunchHandoverRequest[] } | { error: string } {
    const out: LunchHandoverRequest[] = [];
    for (const p of this.includedPeople()) {
      if (!this.personLines(p.id).length) continue;
      const rows = this.takesOf(p.id).filter((t) => t.colleagueId !== null || t.amount !== null);
      if (!rows.length) continue;
      const whose = p.self ? 'your' : `${p.name}’s`;
      if (rows.some((t) => t.colleagueId === null)) return { error: `Pick who takes over part of ${whose} share.` };
      if (rows.some((t) => !t.amount || t.amount <= 0)) return { error: `Enter how much each person takes of ${whose} share.` };
      if (this.handedOver(p.id) - this.subtotal(p.id) > 0.004) return { error: `That's more than ${whose} share.` };
      out.push({ fromColleagueId: p.id, parts: rows.map((t) => ({ colleagueId: t.colleagueId!, amount: t.amount! })) });
    }
    return { handovers: out };
  }

  save(): void {
    const rid = this.restaurantId();
    if (!rid) { this.toast.ok('Pick a restaurant first.'); return; }
    const items = this.includedPeople().flatMap((p) => this.personLines(p.id).map((l) => ({
      colleagueId: p.id, foodItemId: l.foodItemId, itemName: l.itemName, unitPrice: l.unitPrice, quantity: l.quantity,
    })));
    if (items.length === 0) { this.toast.ok('Add at least one item.'); return; }
    const ho = this.handoverRequests();
    if ('error' in ho) { this.toast.ok(ho.error); return; }
    const body = { restaurantId: rid, lunchDate: isoFromPicker(this.date()), note: this.note().trim() || null, items, handovers: ho.handovers };
    this.saving.set(true);
    const req = this.editing() ? this.api.updateLunch(+this.id()!, body) : this.api.createLunch(body);
    req.subscribe({
      next: (l) => {
        this.toast.ok(`Lunch saved: ${rs(l.total)} across ${plural(l.participants.length, 'person', 'people')}.`);
        this.refresh.bump();
        this.router.navigate(['/lunches', l.id], { replaceUrl: true });
      },
      error: (e) => { this.saving.set(false); this.toast.error(e); },
    });
  }

  cancelLink(): string[] {
    return this.editing() ? ['/lunches', this.id()!] : ['/lunches'];
  }
}
