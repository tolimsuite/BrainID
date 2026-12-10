import { iconFontSprite } from './sprite';

const CONTAINER_ID = '__brainid_iconfont__';

export function injectIconFontSprite(): void {
  if (typeof document === 'undefined' || document.getElementById(CONTAINER_ID)) {
    return;
  }
  const container = document.createElement('div');
  container.id = CONTAINER_ID;
  container.setAttribute('aria-hidden', 'true');
  container.style.position = 'absolute';
  container.style.width = '0';
  container.style.height = '0';
  container.style.overflow = 'hidden';
  const parsed = new DOMParser().parseFromString(iconFontSprite, 'image/svg+xml');
  container.appendChild(parsed.documentElement);
  document.body.appendChild(container);
}
