import { Github, Instagram, type LucideIcon } from 'lucide-react';

export interface SocialLink {
  /** Nome curto da rede. */
  name: string;
  /** Texto do tooltip / aria-label. */
  label: string;
  href: string;
  icon: LucideIcon;
}

export const socialLinks: SocialLink[] = [
  {
    name: 'GitHub',
    label: 'GitHub — pedro-dev-stack',
    href: 'https://github.com/pedro-dev-stack',
    icon: Github,
  },
  {
    name: 'Instagram',
    label: 'Instagram — @pedro.stack',
    href: 'https://www.instagram.com/pedro.stack/',
    icon: Instagram,
  },
];
