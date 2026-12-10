import type { SpinProps } from 'antd';
import { Spin } from 'antd';
import { createStyles } from 'antd-style';
import type { ReactElement } from 'react';

const useStyles = createStyles(({ css }) => ({
  container: css({
    display: 'flex',
    alignItems: 'center',
    justifyContent: 'center',
    minHeight: '100vh'
  })
}));

export const PageLoading = (props: SpinProps): ReactElement => {
  const { styles } = useStyles();

  return (
    <div className={styles.container}>
      <Spin size="large" {...props} />
    </div>
  );
};

export default PageLoading;
