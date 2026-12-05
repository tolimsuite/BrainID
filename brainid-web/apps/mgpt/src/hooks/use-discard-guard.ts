import { useCallback, useRef } from 'react';

export function useDiscardGuard<T>(
  form: T,
  open: boolean,
  setOpen: (open: boolean) => void,
  translate: (key: string) => string
) {
  const snapshot = useRef('');

  const markClean = useCallback((value: T) => {
    snapshot.current = JSON.stringify(value);
  }, []);

  const handleOpenChange = useCallback(
    (next: boolean) => {
      if (!next && open && JSON.stringify(form) !== snapshot.current) {
        if (!window.confirm(translate('common.discardChanges'))) {
          return;
        }
      }
      setOpen(next);
    },
    [form, open, setOpen, translate]
  );

  return { markClean, handleOpenChange };
}
