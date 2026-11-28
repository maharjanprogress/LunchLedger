import { Pipe, PipeTransform } from '@angular/core';
import { fmtDay, fmtLong, relDay, rs } from '../core/format';

@Pipe({ name: 'rs', standalone: true })
export class RsPipe implements PipeTransform {
  transform(v: number | null | undefined, short = false): string { return rs(v, { short }); }
}

@Pipe({ name: 'day', standalone: true })
export class DayPipe implements PipeTransform {
  transform(v: string | null | undefined, style: 'short' | 'long' | 'rel' = 'short'): string {
    if (!v) return '—';
    return style === 'long' ? fmtLong(v) : style === 'rel' ? relDay(v) : fmtDay(v);
  }
}
