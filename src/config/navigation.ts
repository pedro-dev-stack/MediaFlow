import { Download, History, Home, Settings, type LucideIcon } from 'lucide-react';

export interface NavItem {
  name: string;
  icon: LucideIcon;
  href: string;
  /** Onde o item aparece na sidebar. Padrão: 'top'. */
  position?: 'top' | 'bottom';
}

export const navItems: NavItem[] = [
  { name: 'Home', icon: Home, href: '/' },
  { name: 'Downloads', icon: Download, href: '/downloads' },
  { name: 'History', icon: History, href: '/history' },
  { name: 'Settings', icon: Settings, href: '/settings', position: 'bottom' },
];