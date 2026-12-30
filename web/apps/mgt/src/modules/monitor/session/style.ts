import { createStyles } from 'antd-style';

const useStyles = createStyles(({ token }) => ({
  dangerLink: {
    color: token.colorError
  },
  dangerIcon: {
    color: token.colorError
  }
}));

export default useStyles;
