import { Cascade } from '@brainid/site-motion/gsap';
import type { PageContainerProps as ProPageContainerProps } from '@ant-design/pro-components';
import { PageContainer as ProPageContainer } from '@ant-design/pro-components';
import type { ReactElement, ReactNode } from 'react';

export interface PageContainerProps extends ProPageContainerProps {
  showBack?: boolean;
  motionKey?: string | number;
}

export const PageContainer = ({
  showBack = false,
  onBack,
  header,
  children,
  motionKey,
  ...rest
}: PageContainerProps): ReactElement => {
  const handleBack = showBack ? (onBack ?? (() => window.history.back())) : onBack;

  return (
    <ProPageContainer header={{ ghost: true, ...header }} onBack={handleBack} {...rest}>
      {children !== undefined && children !== null ? (
        <Cascade delay={0.06} restartKey={motionKey}>
          {children as ReactNode}
        </Cascade>
      ) : null}
    </ProPageContainer>
  );
};

export default PageContainer;
