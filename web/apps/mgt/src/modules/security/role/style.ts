import { createStyles } from 'antd-style';

const useStyles = createStyles(({ token }) => ({
  softPanel: {
    padding: token.paddingLG,
    backgroundColor: token.colorFillQuaternary,
    borderRadius: token.borderRadiusSM
  },
  permissionTree: {
    width: '100%',
    padding: token.paddingSM,
    backgroundColor: token.colorFillQuaternary,
    border: `1px solid ${token.colorBorderSecondary}`,
    borderRadius: token.borderRadiusSM
  },
  disabledAction: {
    color: token.colorTextDisabled,
    cursor: 'not-allowed'
  },
  dangerAction: {
    color: token.colorError
  }
}));

export default useStyles;
