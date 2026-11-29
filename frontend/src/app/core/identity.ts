/**
 * Each colleague keeps one identity colour everywhere (avatar, chips, rows).
 * Hues are chosen for white initials at >= 4.5:1. "Me" always wears the ballpoint ink.
 */
const HUES = ['#B4461B', '#0E6F86', '#6B3FB8', '#16774A', '#9A5B05', '#B0306A', '#3E5BB0', '#5F6B12', '#8A3B2B', '#0D6E64'];

export function identityColor(id: number, self = false): string {
  if (self) return 'var(--ballpoint)';
  return HUES[Math.abs(id) % HUES.length];
}

export function initials(name: string): string {
  const parts = name.trim().split(/\s+/).filter(Boolean);
  if (parts.length === 0) return '?';
  if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase();
  return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
}
