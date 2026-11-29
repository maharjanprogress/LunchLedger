import { Routes } from '@angular/router';
import { authGuard, guestGuard } from './core/guards';
import { ShellComponent } from './layout/shell.component';

export const routes: Routes = [
  { path: 'login', canActivate: [guestGuard], title: 'Sign in · LunchLedger', loadComponent: () => import('./pages/auth/login.page').then((m) => m.LoginPage) },
  { path: 'register', canActivate: [guestGuard], title: 'Create account · LunchLedger', loadComponent: () => import('./pages/auth/register.page').then((m) => m.RegisterPage) },
  { path: 'auth/callback', title: 'Signing in · LunchLedger', loadComponent: () => import('./pages/auth/oauth-callback.page').then((m) => m.OAuthCallbackPage) },
  {
    path: '',
    component: ShellComponent,
    canActivate: [authGuard],
    children: [
      { path: '', title: 'Dashboard · LunchLedger', loadComponent: () => import('./pages/dashboard/dashboard.page').then((m) => m.DashboardPage) },
      { path: 'lunches', title: 'Lunches · LunchLedger', loadComponent: () => import('./pages/lunches/lunches.page').then((m) => m.LunchesPage) },
      { path: 'lunches/new', title: 'Record lunch · LunchLedger', loadComponent: () => import('./pages/lunches/lunch-editor.page').then((m) => m.LunchEditorPage) },
      { path: 'lunches/:id', title: 'Lunch · LunchLedger', loadComponent: () => import('./pages/lunches/lunch-detail.page').then((m) => m.LunchDetailPage) },
      { path: 'lunches/:id/edit', title: 'Edit lunch · LunchLedger', loadComponent: () => import('./pages/lunches/lunch-editor.page').then((m) => m.LunchEditorPage) },
      { path: 'colleagues', title: 'Colleagues · LunchLedger', loadComponent: () => import('./pages/colleagues/colleagues.page').then((m) => m.ColleaguesPage) },
      { path: 'colleagues/:id', title: 'Colleague · LunchLedger', loadComponent: () => import('./pages/colleagues/colleague-detail.page').then((m) => m.ColleagueDetailPage) },
      { path: 'restaurants', title: 'Restaurants · LunchLedger', loadComponent: () => import('./pages/restaurants/restaurants.page').then((m) => m.RestaurantsPage) },
      { path: 'restaurants/:id', title: 'Restaurant · LunchLedger', loadComponent: () => import('./pages/restaurants/restaurant-detail.page').then((m) => m.RestaurantDetailPage) },
      { path: 'payments', title: 'Payments · LunchLedger', loadComponent: () => import('./pages/payments/payments.page').then((m) => m.PaymentsPage) },
      { path: 'friends', title: 'Friends · LunchLedger', loadComponent: () => import('./pages/friends/friends.page').then((m) => m.FriendsPage) },
      { path: 'tabs', title: 'My tabs · LunchLedger', loadComponent: () => import('./pages/tabs/tabs.page').then((m) => m.TabsPage) },
      { path: 'tabs/:id', title: 'Tab · LunchLedger', loadComponent: () => import('./pages/tabs/tab-detail.page').then((m) => m.TabDetailPage) },
      { path: 'reports', title: 'Reports · LunchLedger', loadComponent: () => import('./pages/reports/reports.page').then((m) => m.ReportsPage) },
      { path: 'profile', title: 'Profile · LunchLedger', loadComponent: () => import('./pages/profile/profile.page').then((m) => m.ProfilePage) },
    ],
  },
  { path: '**', redirectTo: '' },
];
