import {
  AppWindowIcon,
  BlocksIcon,
  BookOpenIcon,
  DatabaseZapIcon,
  ExternalLinkIcon,
  FolderOpenIcon,
  GlobeIcon,
  KeyRoundIcon,
  LayoutGridIcon,
  LockKeyholeIcon,
  MailIcon,
  NetworkIcon,
  SettingsIcon,
  ShieldAlertIcon,
  TimerIcon,
  UserPlusIcon,
  UsersIcon,
  type LucideIcon
} from 'lucide-react';

import { NAV_SECTIONS } from '../../../navigation';
import type { QuickActionType } from '../../../services/quick-actions';

export const QUICK_ACTION_ICONS: Record<string, LucideIcon> = {
  grid: LayoutGridIcon,
  users: UsersIcon,
  userPlus: UserPlusIcon,
  blocks: BlocksIcon,
  shield: ShieldAlertIcon,
  key: KeyRoundIcon,
  timer: TimerIcon,
  settings: SettingsIcon,
  apps: AppWindowIcon,
  book: BookOpenIcon,
  mail: MailIcon,
  network: NetworkIcon,
  database: DatabaseZapIcon,
  folder: FolderOpenIcon,
  lock: LockKeyholeIcon,
  globe: GlobeIcon,
  external: ExternalLinkIcon
};

export const QUICK_ACTION_ICON_KEYS = Object.keys(QUICK_ACTION_ICONS);

export function quickActionIcon(icon: string | undefined): LucideIcon {
  return (icon && QUICK_ACTION_ICONS[icon]) || LayoutGridIcon;
}

export type QuickActionPreset = {
  labelKey: string;
  descriptionKey: string;
  icon: string;
  target: string;
  type: QuickActionType;
};

export const PRESET_QUICK_ACTIONS: readonly QuickActionPreset[] = [
  {
    labelKey: 'quickActions.createUser',
    descriptionKey: 'quickActions.createUserDescription',
    icon: 'userPlus',
    target: '/users/list',
    type: 'INTERNAL'
  },
  {
    labelKey: 'quickActions.createApplication',
    descriptionKey: 'quickActions.createApplicationDescription',
    icon: 'blocks',
    target: '/authentication/applications',
    type: 'INTERNAL'
  },
  {
    labelKey: 'quickActions.reviewRisk',
    descriptionKey: 'quickActions.reviewRiskDescription',
    icon: 'shield',
    target: '/security/risk',
    type: 'INTERNAL'
  },
  {
    labelKey: 'quickActions.rotateKeys',
    descriptionKey: 'quickActions.rotateKeysDescription',
    icon: 'key',
    target: '/authentication/keys',
    type: 'INTERNAL'
  },
  {
    labelKey: 'quickActions.terminateSession',
    descriptionKey: 'quickActions.terminateSessionDescription',
    icon: 'timer',
    target: '/tools/sessions',
    type: 'INTERNAL'
  },
  {
    labelKey: 'quickActions.systemSettings',
    descriptionKey: 'quickActions.systemSettingsDescription',
    icon: 'settings',
    target: '/configuration/system',
    type: 'INTERNAL'
  }
];

export type QuickActionMenuOption = {
  value: string;
  groupKey: string;
  labelKey: string;
};

export function quickActionMenuOptions(): QuickActionMenuOption[] {
  const options: QuickActionMenuOption[] = [];
  const seen = new Set<string>();
  for (const section of NAV_SECTIONS) {
    for (const item of section.items) {
      if (!('items' in item)) {
        continue;
      }
      for (const child of item.items) {
        if (child.to === '/home/quick-actions') {
          continue;
        }
        const value = child.hash ? `${child.to}#${child.hash}` : child.to;
        if (seen.has(value)) {
          continue;
        }
        seen.add(value);
        options.push({
          value,
          groupKey: item.labelKey,
          labelKey: child.labelKey
        });
      }
    }
  }
  return options;
}
