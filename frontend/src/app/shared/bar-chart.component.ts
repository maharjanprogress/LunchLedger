import {
  AfterViewInit, ChangeDetectionStrategy, Component, ElementRef, OnDestroy, computed, input, signal, viewChild,
} from '@angular/core';
import { rs } from '../core/format';
import { Bucket } from '../core/models';

interface Bar {
  i: number; x: number; w: number; label: string; b: Bucket;
  others: { y: number; h: number } | null; me: { y: number; h: number } | null;
  topIsMe: boolean;
}

/**
 * Stacked bars: colleagues' share (ink) with my own share (turmeric) on top.
 * One axis, recessive grid, per-bar hover/focus tooltip, legend for the two series.
 */
@Component({
  selector: 'll-bar-chart',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="legend" aria-hidden="true">
      <span><i class="sw others"></i>Colleagues</span>
      <span><i class="sw me"></i>Me</span>
    </div>
    <div class="wrap" #wrap>
      @if (width() > 0) {
        <svg [attr.width]="width()" [attr.height]="height()" role="img" [attr.aria-label]="ariaLabel()">
          @for (t of ticks(); track t.v) {
            <line class="grid" [attr.x1]="padL" [attr.x2]="width()" [attr.y1]="t.y" [attr.y2]="t.y" />
            <text class="tick" [attr.x]="padL - 8" [attr.y]="t.y + 4" text-anchor="end">{{ t.label }}</text>
          }
          @for (bar of bars(); track bar.i) {
            <g>
              @if (bar.others) {
                <path class="others" [attr.d]="segPath(bar.x, bar.others.y, bar.w, bar.others.h, !bar.topIsMe)" />
              }
              @if (bar.me) {
                <path class="me" [attr.d]="segPath(bar.x, bar.me.y, bar.w, bar.me.h, bar.topIsMe)" />
              }
              @if (showLabel(bar.i)) {
                <text class="xlab" [attr.x]="bar.x + bar.w / 2" [attr.y]="height() - 6" text-anchor="middle">{{ bar.label }}</text>
              }
              <rect class="hit" [attr.x]="bar.x - gap / 2" [attr.y]="0" [attr.width]="bar.w + gap" [attr.height]="plotBottom()"
                    tabindex="0" [attr.aria-label]="barLabel(bar.b)"
                    (mouseenter)="active.set(bar.i)" (mouseleave)="active.set(null)" (focus)="active.set(bar.i)" (blur)="active.set(null)" />
            </g>
          }
          <line class="base" [attr.x1]="padL" [attr.x2]="width()" [attr.y1]="plotBottom()" [attr.y2]="plotBottom()" />
        </svg>
        @if (tip(); as t) {
          <div class="tip" [style.left.px]="t.left" [style.top.px]="t.top" role="status">
            <b>{{ t.b.label }}</b>
            <span><i class="sw others"></i>Colleagues <em>{{ fmt(t.b.total - t.b.ownShare) }}</em></span>
            <span><i class="sw me"></i>Me <em>{{ fmt(t.b.ownShare) }}</em></span>
            <span class="tot">Total <em>{{ fmt(t.b.total) }}</em></span>
            <span class="muted">{{ t.b.lunchCount }} {{ t.b.lunchCount === 1 ? 'lunch' : 'lunches' }}</span>
          </div>
        }
      }
    </div>
  `,
  styles: `
    :host { display: block; }
    .legend { display: flex; gap: 16px; font-size: var(--t-sm); color: var(--ink-2); margin-bottom: 8px; }
    .legend span { display: inline-flex; align-items: center; gap: 6px; }
    .sw { display: inline-block; width: 10px; height: 10px; border-radius: 3px; }
    .sw.others { background: var(--series-others); } .sw.me { background: var(--series-me); }
    .wrap { position: relative; width: 100%; }
    svg { display: block; overflow: visible; }
    .grid { stroke: var(--rule-soft); stroke-width: 1; }
    .base { stroke: var(--rule); stroke-width: 1; }
    .tick, .xlab { fill: var(--ink-2); font-size: 12px; font-variant-numeric: tabular-nums; }
    .others { fill: var(--series-others); } .me { fill: var(--series-me); }
    .hit { fill: transparent; cursor: default; outline: none; }
    .hit:focus-visible { stroke: var(--ballpoint); stroke-width: 2; }
    g:hover .others, g:hover .me { filter: brightness(1.08); }
    .tip {
      position: absolute; transform: translate(-50%, calc(-100% - 10px)); pointer-events: none; z-index: 2;
      background: var(--paper); color: var(--ink); border: 1px solid var(--rule); border-radius: 10px; box-shadow: var(--shadow);
      padding: 10px 12px; display: grid; gap: 2px; font-size: var(--t-sm); min-width: 180px; white-space: nowrap;
    }
    .tip span { display: flex; align-items: center; gap: 6px; }
    .tip em { font-style: normal; margin-left: auto; font-variant-numeric: tabular-nums; font-weight: 600; }
    .tip .tot { border-top: 1px solid var(--rule-soft); padding-top: 4px; margin-top: 2px; }
  `,
})
export class BarChartComponent implements AfterViewInit, OnDestroy {
  readonly buckets = input.required<Bucket[]>();
  readonly height = input(220);

  protected readonly padL = 56;
  protected readonly gap = 6;
  protected readonly width = signal(0);
  protected readonly active = signal<number | null>(null);
  private readonly wrap = viewChild<ElementRef<HTMLDivElement>>('wrap');
  private ro?: ResizeObserver;

  protected readonly plotBottom = computed(() => this.height() - 24);

  private readonly max = computed(() => {
    // A day where I took over someone's tab can have more "Me" than total spend: the stack is the larger.
    const m = Math.max(0, ...this.buckets().map((b) => Math.max(b.total, b.ownShare)));
    if (m <= 0) return 1000;
    const step = Math.pow(10, Math.floor(Math.log10(m)));
    return Math.ceil(m / step) * step;
  });

  protected readonly ticks = computed(() => {
    const max = this.max();
    return [0, 0.5, 1].map((f) => ({ v: f, y: this.y(max * f), label: this.short(max * f) }));
  });

  protected readonly bars = computed<Bar[]>(() => {
    const list = this.buckets();
    const n = Math.max(1, list.length);
    const plotW = Math.max(0, this.width() - this.padL - 4);
    const slot = plotW / n;
    const w = Math.max(4, Math.min(44, slot - this.gap));
    return list.map((b, i) => {
      const x = this.padL + 4 + i * slot + (slot - w) / 2;
      const others = Math.max(0, b.total - b.ownShare);
      const yBase = this.plotBottom();
      const hOthers = (others / this.max()) * (yBase - 8);
      const hMe = (b.ownShare / this.max()) * (yBase - 8);
      const segOthers = hOthers > 0 ? { y: yBase - hOthers, h: hOthers } : null;
      // 2px surface gap between the stacked segments
      const meBottom = yBase - hOthers - (segOthers && hMe > 0 ? 2 : 0);
      const segMe = hMe > 0 ? { y: meBottom - hMe, h: hMe } : null;
      return { i, x, w, label: this.shortLabel(b.label), b, others: segOthers, me: segMe, topIsMe: !!segMe };
    });
  });

  protected readonly tip = computed(() => {
    const i = this.active();
    if (i === null) return null;
    const bar = this.bars()[i];
    if (!bar) return null;
    const top = bar.me?.y ?? bar.others?.y ?? this.plotBottom();
    const left = Math.min(Math.max(bar.x + bar.w / 2, 100), this.width() - 100);
    return { left, top, b: bar.b };
  });

  protected readonly ariaLabel = computed(() => {
    const total = this.buckets().reduce((s, b) => s + b.total, 0);
    return `Lunch spending, ${this.buckets().length} periods, ${rs(total)} in total`;
  });

  ngAfterViewInit(): void {
    const el = this.wrap()?.nativeElement;
    if (!el) return;
    this.ro = new ResizeObserver(([e]) => this.width.set(Math.floor(e.contentRect.width)));
    this.ro.observe(el);
  }

  ngOnDestroy(): void {
    this.ro?.disconnect();
  }

  protected showLabel(i: number): boolean {
    const n = this.buckets().length;
    const every = Math.ceil(n / Math.max(1, Math.floor((this.width() - this.padL) / 64)));
    return i % every === 0 || i === n - 1 && n <= 8;
  }

  /** Rect with 4px rounded top corners only when it is the bar's data end. */
  protected segPath(x: number, y: number, w: number, h: number, roundTop: boolean): string {
    const r = roundTop ? Math.min(4, w / 2, h) : 0;
    return `M${x},${y + h} L${x},${y + r} Q${x},${y} ${x + r},${y} L${x + w - r},${y} Q${x + w},${y} ${x + w},${y + r} L${x + w},${y + h} Z`;
  }

  protected fmt(v: number): string { return rs(v); }

  protected barLabel(b: Bucket): string {
    return `${b.label}: total ${rs(b.total)}, colleagues ${rs(b.total - b.ownShare)}, me ${rs(b.ownShare)}`;
  }

  private y(v: number): number {
    return this.plotBottom() - (v / this.max()) * (this.plotBottom() - 8);
  }

  private short(v: number): string {
    if (v >= 100000) return `${+(v / 100000).toFixed(1)}L`;
    if (v >= 1000) return `${+(v / 1000).toFixed(1)}k`;
    return String(Math.round(v));
  }

  private shortLabel(l: string): string {
    return l.replace('Week of ', '');
  }
}
