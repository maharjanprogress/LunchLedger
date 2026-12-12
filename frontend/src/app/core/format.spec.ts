import { intervalLabel, relTime } from './format';

describe('format', () => {
  const now = Date.parse('2026-12-12T10:00:00Z');
  const at = (ms: number) => new Date(now + ms).toISOString();

  it('says how long ago or until a moment, in plain words', () => {
    expect(relTime(at(-20_000), now)).toBe('just now');
    expect(relTime(at(20_000), now)).toBe('in a moment');
    expect(relTime(at(5 * 60_000), now)).toBe('in 5 min');
    expect(relTime(at(-12 * 60_000), now)).toBe('12 min ago');
    expect(relTime(at(-3 * 3600_000), now)).toBe('3 h ago');
    expect(relTime(null, now)).toBe('never');
  });

  it('names check intervals', () => {
    expect(intervalLabel(15)).toBe('Every 15 minutes');
    expect(intervalLabel(60)).toBe('Every hour');
    expect(intervalLabel(360)).toBe('Every 6 hours');
    expect(intervalLabel(1440)).toBe('Once a day');
  });
});
