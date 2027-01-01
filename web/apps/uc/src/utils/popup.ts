import { isTrustedPopupMessage, resolvePopupOrigin } from '@brainid/site-utils';

export type PopupMessageHandler = (event: MessageEvent, popup: Window | null) => void;

export function openPopup(
  path: string,
  handlerMessage: PopupMessageHandler,
  width = 600,
  height = 600
): Window | null {
  const screenLeft = window.screenLeft ?? window.screenX;
  const screenTop = window.screenTop ?? window.screenY;
  const innerWidth =
    window.innerWidth || document.documentElement.clientWidth || window.screen.width;
  const innerHeight =
    window.innerHeight || document.documentElement.clientHeight || window.screen.height;
  const left = (innerWidth - width) / 2 + screenLeft;
  const top = (innerHeight - height) / 2 + screenTop;

  // Only accept messages from this popup whose origin matches the origin serving the popup path.
  const expectedOrigin = resolvePopupOrigin(path);
  const popup = window.open(
    path,
    'popup',
    `height=${height}, width=${width}, top=${top},left=${left}, toolbar=no, menubar=no, scrollbars=no, resizable=no,location=no, status=no`
  );

  window.addEventListener(
    'message',
    (event) => {
      if (event.origin !== expectedOrigin) {
        return;
      }
      if (!isTrustedPopupMessage(event, popup, expectedOrigin)) {
        return;
      }
      handlerMessage(event, popup);
    },
    false
  );

  return popup;
}
