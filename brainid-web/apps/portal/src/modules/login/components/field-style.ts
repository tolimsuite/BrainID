import { createStyles } from 'antd-style';

export default createStyles(({ token }) => ({
  field: {
    '.icon': {
      color: token.colorPrimary,
      fontSize: token.fontSize
    }
  }
}));
