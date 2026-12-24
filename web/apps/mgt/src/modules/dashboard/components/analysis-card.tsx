import { Card } from 'antd';
import { createStyles } from 'antd-style';
import type { ReactElement, ReactNode } from 'react';

const useStyles = createStyles(({ css }) => ({
  card: css({
    height: '100%',
    borderRadius: 'var(--brainid-radius-lg)',
    border: '1px solid var(--brainid-border-subtle)',
    backgroundColor: 'var(--brainid-surface)',
    boxShadow: 'var(--brainid-shadow-sm)'
  }),
  header: css({
    display: 'flex',
    flexWrap: 'wrap',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: '12px 16px',
    marginBottom: 20
  }),
  title: css({
    margin: 0,
    color: 'var(--brainid-text)',
    fontSize: 16,
    fontWeight: 600,
    letterSpacing: '-0.01em',
    lineHeight: 1.4
  }),
  body: css({
    flex: 1,
    minHeight: 0
  })
}));

export interface AnalysisCardProps {
  title: string;
  extra?: ReactNode;
  children: ReactNode;
}

export const AnalysisCard = ({ title, extra, children }: AnalysisCardProps): ReactElement => {
  const { styles } = useStyles();

  return (
    <Card className={styles.card} styles={{ body: { display: 'flex', flexDirection: 'column', height: '100%' } }}>
      <div className={styles.header}>
        <h2 className={styles.title}>{title}</h2>
        {extra}
      </div>
      <div className={styles.body}>{children}</div>
    </Card>
  );
};

export default AnalysisCard;
