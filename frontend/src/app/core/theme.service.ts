import { Injectable, signal } from '@angular/core';

@Injectable({ providedIn: 'root' })
export class ThemeService {
  readonly dark = signal(document.documentElement.classList.contains('dark'));

  toggle(): void {
    const next = !this.dark();
    this.dark.set(next);
    document.documentElement.classList.toggle('dark', next);
    localStorage.setItem('ll.theme', next ? 'dark' : 'light');
    document.querySelector('meta[name=theme-color]')?.setAttribute('content', next ? '#6F1426' : '#9E1B32');
  }
}
