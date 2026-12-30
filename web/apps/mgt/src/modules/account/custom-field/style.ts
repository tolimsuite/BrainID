import { createStyles } from 'antd-style';

const useStyles = createStyles(({ token }) => ({
  dangerAction: {
    color: token.colorError
  }
}));

export default useStyles;
