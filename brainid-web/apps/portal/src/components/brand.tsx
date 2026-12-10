import { useTranslation } from '@brainid/site-i18n/react';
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
    height: 32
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

  return (
    <div className={cx(styles.brand, className)}>
      <img
        alt="BrainID"
        className={styles.logo}
        src="/ui-assets/BrainID.svg"
        width={32}
        height={32}
      />
      <span className={styles.name}>{t('app.brand')}</span>
    </div>
  );
};

export default Brand;
