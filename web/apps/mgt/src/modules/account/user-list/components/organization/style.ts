import { createStyles } from 'antd-style';

const useStyle = createStyles(({ css, prefixCls, token }) => {
  const prefix = 'account-organization';
  return css`
    .${prefix} {
      &-tree {
        margin-top: 10px;

        .${prefixCls}-tree {
          &-title {
            width: 100%;
          }

          &-switcher {
            display: flex;
            flex-wrap: nowrap;
            align-content: center;
            align-items: center;
            justify-content: center;

            &:before {
              top: 0;
              bottom: 0;
              margin-block: auto;
            }
          }

          &-treenode {
            align-items: center;
            height: 30px;
            padding-bottom: 0;
            overflow: hidden;
          }

          .${prefixCls}-tree-node-content-wrapper {
            overflow: auto;
          }
        }
      }

      &-item {
        position: relative;
        display: flex;
        justify-content: space-between;
        width: 100%;
        align-items: center;

        &-title {
          width: 100%;
          overflow: hidden;
          line-height: 30px;
          white-space: nowrap;
          text-overflow: ellipsis;
        }

        &-action {
          display: flex;
          align-items: center;
          font-weight: 400;
          font-size: 14px;

          &-text {
            padding-inline-start: 4px;
          }
        }
      }

      &-dropdown {
        min-width: 70px;

        &-more {
          display: flex;
          flex-direction: row;
          flex-wrap: nowrap;
          align-content: center;
          align-items: center;
          justify-content: center;
          width: 28px;
          height: 24px;
          font-size: 20px;

          &:hover {
            background-color: var(--brainid-fill-subtle);
            border-radius: ${token.borderRadius}px;
          }
        }
      }
    }
  `;
});

export default useStyle;
