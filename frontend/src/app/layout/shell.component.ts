import { ChangeDetectionStrategy, Component, DestroyRef, effect, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatMenuModule } from '@angular/material/menu';
import { MatTooltipModule } from '@angular/material/tooltip';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter } from 'rxjs';
import { Api } from '../core/api.service';
import { AuthService } from '../core/auth.service';
import { RefreshService } from '../core/refresh.service';
import { ThemeService } from '../core/theme.service';
import { AvatarComponent } from '../shared/avatar.component';

interface NavItem { path: string; label: string; icon: string; exact?: boolean; badge?: 'requests' | 'tabs' | 'review'; }

@Component({
  selector: 'll-shell',
  standalone: true,
  imports: [RouterOutlet, RouterLink, RouterLinkActive, MatIconModule, MatButtonModule, MatMenuModule, MatTooltipModule, AvatarComponent],
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './shell.component.html',
  styleUrl: './shell.component.scss',
})
export class ShellComponent {
  protected auth = inject(AuthService);
  protected theme = inject(ThemeService);
  private api = inject(Api);
  private refresh = inject(RefreshService);
  private destroyRef = inject(DestroyRef);

  protected readonly requests = signal(0);
  protected readonly tabsOwing = signal(0);
  protected readonly toReview = signal(0);

  protected readonly nav: NavItem[] = [
    { path: '/', label: 'Dashboard', icon: 'space_dashboard', exact: true },
    { path: '/lunches', label: 'Lunches', icon: 'lunch_dining' },
    { path: '/colleagues', label: 'Colleagues', icon: 'group' },
    { path: '/payments', label: 'Payments', icon: 'payments' },
    { path: '/restaurants', label: 'Restaurants', icon: 'storefront' },
    { path: '/reports', label: 'Reports', icon: 'bar_chart' },
    { path: '/friends', label: 'Friends', icon: 'person_add', badge: 'requests' },
    { path: '/tabs', label: 'My tabs', icon: 'receipt_long', badge: 'tabs' },
    { path: '/settings/payments', label: 'Payment settings', icon: 'qr_code_2', badge: 'review' },
  ];
  protected readonly more = this.nav.slice(3);

  constructor() {
    effect(() => {
      this.refresh.tick();
      this.loadBadges();
    });
    inject(Router).events.pipe(filter((e) => e instanceof NavigationEnd), takeUntilDestroyed(this.destroyRef))
      .subscribe(() => this.loadBadges());
  }

  protected badge(item: NavItem): number {
    switch (item.badge) {
      case 'requests': return this.requests();
      case 'tabs': return this.tabsOwing();
      case 'review': return this.toReview();
      default: return 0;
    }
  }

  private loadBadges(): void {
    this.api.friendRequests().subscribe({ next: (r) => this.requests.set(r.incoming.length), error: () => {} });
    this.api.tabs().subscribe({ next: (t) => this.tabsOwing.set(t.tabs.filter((x) => x.totals.balance > 0).length), error: () => {} });
    this.api.gmailReviewCount().subscribe({ next: (r) => this.toReview.set(r.count), error: () => {} });
  }
}
