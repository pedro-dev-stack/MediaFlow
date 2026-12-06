import clsx from 'clsx';
import { twMerge } from 'tailwind-merge';

export function cn(...inputs: ClassValue[]): string {
  return twMerge(clsx(inputs as string[]));
}

type ClassValue = string | number | boolean | null | undefined | ClassArray | ClassObject;
interface ClassArray extends Array<ClassValue> {
  d?: ClassValue;
}
interface ClassObject {
  [key: string]: ClassValue;
}

/** Adiciona https:// quando o usuário cola algo como "www.site.com/video". */
export function normalizeUrl(raw: string): string {
  const value = raw.trim();
  if (!value) return '';
  if (/^https?:\/\//i.test(value)) return value;
  if (/^(www\.)?[a-z0-9-]+(\.[a-z0-9-]+)+([/?#]|$)/i.test(value)) return `https://${value}`;
  return value;
}

export function formatDuration(seconds: number): string {
  if (!seconds || seconds === Infinity) return '--';

  const hours = Math.floor(seconds / 3600);
  const minutes = Math.floor((seconds % 3600) / 60);
  const secs = Math.floor(seconds % 60);

  if (hours > 0) {
    return `${hours}:${minutes.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}`;
  }

  return `${minutes}:${secs.toString().padStart(2, '0')}`;
}

export function formatSize(bytes: number | undefined): string {
  if (!bytes || bytes === Infinity) return '--';

  const units = ['B', 'KB', 'MB', 'GB', 'TB'];
  const unitIndex = Math.floor(Math.log10(bytes) / 3);
  const size = bytes / Math.pow(1024, unitIndex);

  return `${size.toFixed(1)} ${units[unitIndex]}`;
}

/** 1234 → "1.2K", 1500000 → "1.5M". */
export function formatCount(value: number | null | undefined): string {
  if (value == null || !Number.isFinite(value)) return '--';
  if (value < 1000) return String(Math.round(value));

  const units = [
    { limit: 1_000_000_000, suffix: 'B' },
    { limit: 1_000_000, suffix: 'M' },
    { limit: 1_000, suffix: 'K' },
  ];
  const unit = units.find(({ limit }) => value >= limit);
  if (!unit) return String(Math.round(value));

  const scaled = value / unit.limit;
  return `${scaled >= 10 ? Math.round(scaled) : scaled.toFixed(1)}${unit.suffix}`;
}

export function formatSpeed(bytesPerSecond: number): string {
  return `${formatSize(bytesPerSecond)}/s`;
}

export function formatTimestamp(isoString: string): string {
  return new Date(isoString).toLocaleString();
}

const SITE_PATTERNS: { pattern: RegExp; name: string }[] = [
  { pattern: /(^|\.)youtube\.com$|(^|\.)youtu\.be$/, name: 'YouTube' },
  { pattern: /(^|\.)instagram\.com$/, name: 'Instagram' },
  { pattern: /(^|\.)facebook\.com$|(^|\.)fb\.watch$/, name: 'Facebook' },
  { pattern: /(^|\.)tiktok\.com$/, name: 'TikTok' },
  { pattern: /(^|\.)(twitter|x)\.com$/, name: 'X' },
  { pattern: /(^|\.)vimeo\.com$/, name: 'Vimeo' },
  { pattern: /(^|\.)twitch\.tv$/, name: 'Twitch' },
  { pattern: /(^|\.)spotify\.com$/, name: 'Spotify' },
  { pattern: /(^|\.)soundcloud\.com$/, name: 'SoundCloud' },
  { pattern: /(^|\.)reddit\.com$/, name: 'Reddit' },
  { pattern: /(^|\.)dailymotion\.com$/, name: 'Dailymotion' },
  { pattern: /(^|\.)threads\.net$/, name: 'Threads' },
  { pattern: /(^|\.)kick\.com$/, name: 'Kick' },
  { pattern: /(^|\.)pinterest\.[a-z.]+$/, name: 'Pinterest' },
];

/** Nome do site reconhecido a partir da URL (badge "detected"). */
export function detectSite(url: string): string | null {
  const normalized = normalizeUrl(url);
  if (!normalized) return null;

  let host: string;
  try {
    host = new URL(normalized).hostname.toLowerCase().replace(/^www\./, '');
  } catch {
    return null;
  }

  const known = SITE_PATTERNS.find(({ pattern }) => pattern.test(host));
  if (known) return known.name;

  const [first] = host.split('.');
  return first || null;
}

export function generateId(): string {
  return Math.random().toString(36).substring(2) + Date.now().toString(36);
}
