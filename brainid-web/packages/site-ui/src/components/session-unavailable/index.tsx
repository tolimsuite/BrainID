import { Button, Result } from 'antd';
import { createStyles } from 'antd-style';
import type { ReactElement } from 'react';

const useStyles = createStyles(({ css, token }) => ({
  container: css({
    display: 'flex',
    alignItems: 'center',
    justifyContent: 'center',
    minHeight: '100vh',
    padding: token.padding
  })
}));

export interface SessionUnavailableProps {
  title: string;
  description: string;
  retryLabel: string;
  retrying?: boolean;
  onRetry: () => void;
}

export const SessionUnavailable = ({
  title,
  description,
  retryLabel,
  retrying = false,
  onRetry
}: SessionUnavailableProps): ReactElement => {
  const { styles } = useStyles();

  return (
    <div className={styles.container}>
      <Result
        status="500"
        title={title}
        subTitle={description}
        extra={
          <Button type="primary" loading={retrying} onClick={onRetry}>
            {retryLabel}
          </Button>
        }
      />
    </div>
  );
};

export default SessionUnavailable;
