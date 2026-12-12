import { HttpErrorResponse } from '@angular/common/http';

/** The business calendar is Asia/Kathmandu; dates travel as 'YYYY-MM-DD'. */
export const TZ = 'Asia/Kathmandu';

const money = new Intl.NumberFormat('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
const moneyShort = new Intl.NumberFormat('en-IN', { maximumFractionDigits: 0 });

/** Rs. 1,00,000.00 (South Asian digit grouping). */
export function rs(v: number | null | undefined, opts: { short?: boolean } = {}): string {
  const n = v ?? 0;
  const s = opts.short && Number.isInteger(n) ? moneyShort.format(Math.abs(n)) : money.format(Math.abs(n));
  return `${n < 0 ? '−' : ''}Rs. ${s}`;
}

export function todayIso(): string {
  return isoFromDate(new Date());
}

/** A Date's calendar day in Kathmandu as YYYY-MM-DD. */
export function isoFromDate(d: Date): string {
  const parts = new Intl.DateTimeFormat('en-CA', { timeZone: TZ, year: 'numeric', month: '2-digit', day: '2-digit' }).format(d);
  return parts; // en-CA formats as YYYY-MM-DD
}

/** For datepicker values: a local Date for the given ISO day (midnight local). */
export function dateFromIso(iso: string): Date {
  const [y, m, d] = iso.split('-').map(Number);
  return new Date(y, m - 1, d);
}

/** Datepicker gives local-midnight Dates; read their local calendar day. */
export function isoFromPicker(d: Date): string {
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${y}-${m}-${day}`;
}

export function addDays(iso: string, n: number): string {
  const d = dateFromIso(iso);
  d.setDate(d.getDate() + n);
  return isoFromPicker(d);
}

export function monthBounds(iso: string): { from: string; to: string } {
  const d = dateFromIso(iso);
  const from = new Date(d.getFullYear(), d.getMonth(), 1);
  const to = new Date(d.getFullYear(), d.getMonth() + 1, 0);
  return { from: isoFromPicker(from), to: isoFromPicker(to) };
}

export function shiftMonth(iso: string, n: number): string {
  const d = dateFromIso(iso);
  return isoFromPicker(new Date(d.getFullYear(), d.getMonth() + n, 1));
}

const dayFmt = new Intl.DateTimeFormat('en-GB', { weekday: 'short', day: 'numeric', month: 'short' });
const longFmt = new Intl.DateTimeFormat('en-GB', { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' });
const monthFmt = new Intl.DateTimeFormat('en-GB', { month: 'long', year: 'numeric' });

export function fmtDay(iso?: string | null): string {
  return iso ? dayFmt.format(dateFromIso(iso)) : '—';
}
export function fmtLong(iso: string): string {
  return longFmt.format(dateFromIso(iso));
}
export function fmtMonth(iso: string): string {
  return monthFmt.format(dateFromIso(iso));
}

/** "today", "yesterday", "3 days ago", or the date. */
export function relDay(iso?: string | null): string {
  if (!iso) return 'never';
  const diff = Math.round((dateFromIso(todayIso()).getTime() - dateFromIso(iso).getTime()) / 86400000);
  if (diff === 0) return 'today';
  if (diff === 1) return 'yesterday';
  if (diff > 1 && diff < 7) return `${diff} days ago`;
  return fmtDay(iso);
}

export function errorMessage(err: unknown, fallback = 'Something went wrong. Please try again.'): string {
  if (err instanceof HttpErrorResponse) {
    if (err.status === 0) return "Can't reach LunchLedger. Check your connection and try again.";
    const msg = (err.error && typeof err.error === 'object' && 'message' in err.error) ? String(err.error.message) : null;
    return msg || fallback;
  }
  return fallback;
}

export const METHOD_LABEL: Record<string, string> = {
  CASH: 'Cash', WALLET: 'Wallet (eSewa, Khalti…)', BANK_TRANSFER: 'Bank transfer', OTHER: 'Other',
};
export const METHOD_SHORT: Record<string, string> = { CASH: 'Cash', WALLET: 'Wallet', BANK_TRANSFER: 'Bank', OTHER: 'Other' };

export function plural(n: number, one: string, many = one + 's'): string {
  return `${n} ${n === 1 ? one : many}`;
}

const timeFmt = new Intl.DateTimeFormat('en-GB', { timeZone: TZ, day: 'numeric', month: 'short', hour: 'numeric', minute: '2-digit', hour12: true });

/** An instant as Kathmandu wall time: "12 Dec, 3:40 pm". */
export function fmtTime(iso?: string | null): string {
  return iso ? timeFmt.format(new Date(iso)) : '—';
}

/** "just now", "5 min ago", "in 12 min", "3 h ago"; a day or more away shows the date and time. */
export function relTime(iso: string | null | undefined, now = Date.now()): string {
  if (!iso) return 'never';
  const diff = Date.parse(iso) - now;
  const mins = Math.round(Math.abs(diff) / 60000);
  if (mins < 1) return diff > 0 ? 'in a moment' : 'just now';
  if (mins < 60) return diff > 0 ? `in ${mins} min` : `${mins} min ago`;
  const hours = Math.round(mins / 60);
  if (hours < 24) return diff > 0 ? `in ${hours} h` : `${hours} h ago`;
  return fmtTime(iso);
}

/** 15 → "Every 15 minutes", 60 → "Every hour", 1440 → "Once a day". */
export function intervalLabel(minutes: number): string {
  if (minutes === 1440) return 'Once a day';
  if (minutes === 60) return 'Every hour';
  if (minutes < 60 || minutes % 60 !== 0) return `Every ${minutes} minutes`;
  return `Every ${minutes / 60} hours`;
}
