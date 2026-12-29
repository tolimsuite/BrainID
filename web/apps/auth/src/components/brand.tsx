import { useTranslation } from '@brainid/site-i18n/react';
import { useSystemConfig } from '@brainid/site-ui';
import { createStyles } from 'antd-style';
import type { ReactElement } from 'react';

const useStyles = createStyles(({ token, css }) => ({
  brand: css({
    display: 'inline-flex',
    alignItems: 'center',
    gap: 8
  }),
  logo: css({
    width: 32,
    height: 32,
    objectFit: 'contain'
  }),
  name: css({
    color: token.colorText,
    fontSize: 16,
    fontWeight: 600
  })
}));

export interface BrandProps {
  className?: string;
}

export const Brand = ({ className }: BrandProps): ReactElement => {
  const t = useTranslation();
  const { styles, cx } = useStyles();
  const { name, iconUrl } = useSystemConfig();

  return (
    <div className={cx(styles.brand, className)}>
      <img
        alt={name}
        className={styles.logo}
        src={iconUrl}
        width={32}
        height={32}
      />
      <span className={styles.name}>{t('app.brand', { name })}</span>
    </div>
  );
};

export default Brand;
