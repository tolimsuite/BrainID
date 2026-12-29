import { PageTransition } from '@brainid/site-motion';
import { Outlet, useLocation } from '@@/exports';
import type { ReactElement } from 'react';

export const PageMotionLayout = (): ReactElement => {
  const { pathname } = useLocation();

  return (
    <PageTransition transitionKey={pathname}>
      <Outlet />
    </PageTransition>
  );
};

export default PageMotionLayout;
