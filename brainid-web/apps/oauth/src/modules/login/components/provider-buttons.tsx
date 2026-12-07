import { Button } from '@brainid/share-ui';
import { Loader2Icon, MessageCircleIcon } from 'lucide-react';

import { useI18n } from '../../../i18n';
import type { SocialProvider } from '../model';

type ProviderButtonsProps = {
  buttons: SocialProvider[];
  loading: string | null;
  onSelect: (provider: string) => void;
};

export function ProviderButtons({ buttons, loading, onSelect }: ProviderButtonsProps) {
  const { t } = useI18n();

  return (
    <div className="flex justify-center gap-2">
      {buttons.map((item) => {
        const name = t(item.nameKey);
        return (
          <Button
            key={item.provider}
            type="button"
            variant="outline"
            size="icon-lg"
            aria-label={name}
            title={name}
            disabled={loading !== null}
            onClick={() => onSelect(item.provider)}
            className="size-10 rounded-xl"
          >
            {loading === item.provider ? (
              <Loader2Icon className="size-4 animate-spin text-muted-foreground" aria-hidden />
            ) : item.icon ? (
              <img src={item.icon} alt="" className="size-6" />
            ) : (
              <MessageCircleIcon className="size-5 text-muted-foreground" aria-hidden />
            )}
          </Button>
        );
      })}
    </div>
  );
}
