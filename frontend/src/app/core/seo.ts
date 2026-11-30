import { DOCUMENT } from '@angular/common';
import { Injectable, inject } from '@angular/core';
import { Meta, Title } from '@angular/platform-browser';
import { ActivatedRouteSnapshot, RouterStateSnapshot, TitleStrategy } from '@angular/router';

/** The public address. Canonical links, og:url and the sitemap all use it. Keep in step with public/robots.txt and public/sitemap.xml. */
export const SITE_URL = 'https://lunch.progress.com.np';

/** Route `data.seo` for pages search engines may index. Routes without it are marked noindex. */
export interface RouteSeo { description: string; }

/**
 * Sets the page title from the route (as the default strategy does), plus the description, robots,
 * canonical and Open Graph tags. Runs at pre-render time too, so the public pages ship with their tags.
 */
@Injectable()
export class SeoTitleStrategy extends TitleStrategy {
  private readonly title = inject(Title);
  private readonly meta = inject(Meta);
  private readonly doc = inject(DOCUMENT);

  override updateTitle(state: RouterStateSnapshot): void {
    const title = this.buildTitle(state) ?? 'LunchLedger';
    this.title.setTitle(title);

    const seo = deepest(state.root).data['seo'] as RouteSeo | undefined;
    if (!seo) {
      this.meta.updateTag({ name: 'robots', content: 'noindex' });
      this.setCanonical(null);
      return;
    }
    const path = state.url.split(/[?#]/)[0];
    const url = SITE_URL + (path === '/' ? '/' : path.replace(/\/$/, ''));
    this.meta.updateTag({ name: 'robots', content: 'index, follow' });
    this.meta.updateTag({ name: 'description', content: seo.description });
    this.meta.updateTag({ property: 'og:title', content: title });
    this.meta.updateTag({ property: 'og:description', content: seo.description });
    this.meta.updateTag({ property: 'og:url', content: url });
    this.setCanonical(url);
  }

  private setCanonical(url: string | null): void {
    let link = this.doc.head.querySelector<HTMLLinkElement>('link[rel="canonical"]');
    if (!url) { link?.remove(); return; }
    if (!link) {
      link = this.doc.createElement('link');
      link.setAttribute('rel', 'canonical');
      this.doc.head.appendChild(link);
    }
    link.setAttribute('href', url);
  }
}

function deepest(route: ActivatedRouteSnapshot): ActivatedRouteSnapshot {
  while (route.firstChild) route = route.firstChild;
  return route;
}
