import { Alert } from 'antd';
import { createStyles } from 'antd-style';
import type { ReactElement, ReactNode } from 'react';
import Marquee from 'react-fast-marquee';

export interface BannerProps {
  children: ReactNode;
  play?: boolean;
}

const useStyles = createStyles(({ css }) => ({
  content: css({
    whiteSpace: 'nowrap',
    overflow: 'hidden',
    textOverflow: 'ellipsis',
    textAlign: 'center',
    color: 'black',
    '@media (prefers-reduced-motion: reduce)': {
      '& .rfm-marquee': {
        animation: 'none'
      }
    }
  })
}));

const stripedBackground =
  'repeating-linear-gradient(35deg, hsl(196 120% 85%), hsl(196 120% 85%) 20px, hsl(196 120% 95%) 10px, hsl(196 120% 95%) 40px)';

export const Banner = ({ children, play = false }: BannerProps): ReactElement => {
  const { styles } = useStyles();

  return (
    <Alert
      style={{ padding: 0, background: stripedBackground }}
      message={
        <div className={styles.content}>
          {play ? (
            <Marquee pauseOnHover gradient={false}>
              {children}
            </Marquee>
          ) : (
            children
          )}
        </div>
      }
      showIcon={false}
      banner
      type="info"
    />
  );
};

export default Banner;
