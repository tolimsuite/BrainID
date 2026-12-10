import type { PageContainerProps as ProPageContainerProps } from '@ant-design/pro-components';
import { PageContainer as ProPageContainer } from '@ant-design/pro-components';
import type { ReactElement } from 'react';

export interface PageContainerProps extends ProPageContainerProps {
  showBack?: boolean;
}

export const PageContainer = ({
  showBack = false,
  onBack,
  header,
  ...rest
}: PageContainerProps): ReactElement => {
  const handleBack = showBack ? (onBack ?? (() => window.history.back())) : onBack;

  return <ProPageContainer header={{ ghost: true, ...header }} onBack={handleBack} {...rest} />;
};

export default PageContainer;
