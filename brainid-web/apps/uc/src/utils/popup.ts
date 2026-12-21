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

  const popup = window.open(
    path,
    'popup',
    `height=${height}, width=${width}, top=${top},left=${left}, toolbar=no, menubar=no, scrollbars=no, resizable=no,location=no, status=no`
  );

  window.addEventListener('message', (event) => handlerMessage(event, popup), false);

  return popup;
}
