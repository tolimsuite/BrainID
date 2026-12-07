import { useEffect, useState } from 'react';

import { MFA_QR_OPTIONS } from '../model';

export function useQrCode(uri: string | undefined): string | null {
  const [image, setImage] = useState<string | null>(null);

  useEffect(() => {
    if (!uri) {
      setImage(null);
      return undefined;
    }
    let cancelled = false;
    void import('qrcode')
      .then(({ default: QRCode }) => QRCode.toDataURL(uri, MFA_QR_OPTIONS))
      .then((dataUrl) => {
        if (!cancelled) {
          setImage(dataUrl);
        }
      })
      .catch(() => {
        if (!cancelled) {
          setImage(null);
        }
      });
    return () => {
      cancelled = true;
    };
  }, [uri]);

  return image;
}
