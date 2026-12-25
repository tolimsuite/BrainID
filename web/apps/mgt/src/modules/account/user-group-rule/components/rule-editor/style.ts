import { createStyles } from 'antd-style';

const useStyle = createStyles(({ token }) => ({
  group: {
    border: `1px solid ${token.colorBorderSecondary}`,
    borderRadius: token.borderRadiusLG,
    padding: token.paddingSM,
    backgroundColor: token.colorFillAlter,
    display: 'flex',
    flexDirection: 'column',
    gap: token.marginXS
  },
  nested: {
    marginLeft: token.marginSM,
    backgroundColor: token.colorBgContainer
  },
  header: {
    display: 'flex',
    justifyContent: 'space-between',
    alignItems: 'center',
    gap: token.marginXS,
    flexWrap: 'wrap'
  },
  row: {
    display: 'flex',
    gap: token.marginXS,
    alignItems: 'center',
    flexWrap: 'wrap'
  },
  fieldSelect: {
    width: 150
  },
  operatorSelect: {
    width: 160
  },
  keyInput: {
    width: 160
  },
  valueControl: {
    flex: 1,
    minWidth: 200
  }
}));

export default useStyle;
