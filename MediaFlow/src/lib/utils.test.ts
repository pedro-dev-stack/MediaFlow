import { describe, expect, it } from 'vitest';
import {
  detectSite,
  formatCount,
  formatDuration,
  formatSize,
  normalizeUrl,
} from '@/lib/utils';

describe('normalizeUrl', () => {
  it('keeps http(s) links untouched', () => {
    expect(normalizeUrl('https://youtu.be/abc')).toBe('https://youtu.be/abc');
    expect(normalizeUrl('http://example.com/v')).toBe('http://example.com/v');
  });

  it('adds https:// to bare domains', () => {
    expect(normalizeUrl('www.instagram.com/reel/abc')).toBe('https://www.instagram.com/reel/abc');
    expect(normalizeUrl('facebook.com/watch?v=1')).toBe('https://facebook.com/watch?v=1');
  });

  it('trims whitespace and rejects empty input', () => {
    expect(normalizeUrl('   ')).toBe('');
    expect(normalizeUrl('  https://x.com/a  ')).toBe('https://x.com/a');
  });

  it('leaves non-URL text alone', () => {
    expect(normalizeUrl('not a link')).toBe('not a link');
  });
});

describe('detectSite', () => {
  it('recognises known hosts, including www and subdomains', () => {
    expect(detectSite('https://www.youtube.com/watch?v=1')).toBe('YouTube');
    expect(detectSite('https://youtu.be/abc')).toBe('YouTube');
    expect(detectSite('https://music.youtube.com/watch?v=1')).toBe('YouTube');
    expect(detectSite('https://www.instagram.com/reel/abc')).toBe('Instagram');
    expect(detectSite('https://fb.watch/abc')).toBe('Facebook');
    expect(detectSite('https://x.com/user/status/1')).toBe('X');
  });

  it('falls back to the first label for unknown hosts', () => {
    expect(detectSite('https://vimeo.com/1')).toBe('Vimeo');
    expect(detectSite('https://somedomain.tv/v/1')).toBe('somedomain');
  });

  it('returns null when there is no URL', () => {
    expect(detectSite('')).toBeNull();
    expect(detectSite('hello')).toBeNull();
  });
});

describe('formatCount', () => {
  it('formats thousands, millions and billions', () => {
    expect(formatCount(999)).toBe('999');
    expect(formatCount(1500)).toBe('1.5K');
    expect(formatCount(25000)).toBe('25K');
    expect(formatCount(1_500_000)).toBe('1.5M');
    expect(formatCount(2_400_000_000)).toBe('2.4B');
  });

  it('handles missing values', () => {
    expect(formatCount(null)).toBe('--');
    expect(formatCount(undefined)).toBe('--');
  });
});

describe('formatDuration', () => {
  it('formats minutes and hours', () => {
    expect(formatDuration(0)).toBe('--');
    expect(formatDuration(59)).toBe('0:59');
    expect(formatDuration(212)).toBe('3:32');
    expect(formatDuration(3725)).toBe('1:02:05');
  });
});

describe('formatSize', () => {
  it('formats bytes with units', () => {
    expect(formatSize(0)).toBe('--');
    expect(formatSize(1024)).toBe('1.0 KB');
    expect(formatSize(5 * 1024 * 1024)).toBe('5.0 MB');
  });
});
