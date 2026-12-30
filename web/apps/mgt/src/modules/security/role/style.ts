import { createStyles } from 'antd-style';

const useStyles = createStyles(({ token }) => ({
  softPanel: {
    padding: token.paddingLG,
    backgroundColor: token.colorFillQuaternary,
    borderRadius: token.borderRadiusSM
  },
  permissionGroups: {
    display: 'flex',
    flexDirection: 'column',
    gap: token.marginMD,
    width: '100%'
  },
  permissionGroup: {
    margin: 0,
    padding: 0,
    border: 'none'
  },
  permissionGroupTitle: {
    marginBottom: token.marginXS,
    color: token.colorText,
    fontWeight: 600
  },
  permissionList: {
    display: 'flex',
    flexWrap: 'wrap',
    gap: token.marginSM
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
