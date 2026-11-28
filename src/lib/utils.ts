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

export function formatSpeed(bytesPerSecond: number): string {
  return `${formatSize(bytesPerSecond)}/s`;
}

export function formatTimestamp(isoString: string): string {
  return new Date(isoString).toLocaleString();
}

export function generateId(): string {
  return Math.random().toString(36).substring(2) + Date.now().toString(36);
}
