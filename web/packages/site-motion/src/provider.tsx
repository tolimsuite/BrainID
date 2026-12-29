import { MotionConfig, useReducedMotion as useMotionReducedMotion } from 'motion/react';
import { createContext, useContext } from 'react';
import type { ReactElement, ReactNode } from 'react';

export type MotionPreference = 'user' | 'reduce' | 'no-preference';

const MotionPreferenceContext = createContext<MotionPreference>('user');

export interface SiteMotionProviderProps {
  children: ReactNode;
  preference?: MotionPreference;
}

export function SiteMotionProvider({
  children,
  preference = 'user'
}: SiteMotionProviderProps): ReactElement {
  const reducedMotion =
    preference === 'reduce' ? 'always' : preference === 'no-preference' ? 'never' : 'user';

  return (
    <MotionPreferenceContext.Provider value={preference}>
      <MotionConfig reducedMotion={reducedMotion}>{children}</MotionConfig>
    </MotionPreferenceContext.Provider>
  );
}

export function useReducedMotion(): boolean {
  const preference = useContext(MotionPreferenceContext);
  const prefersReducedMotion = useMotionReducedMotion();

  if (preference === 'reduce') {
    return true;
  }
  if (preference === 'no-preference') {
    return false;
  }
  return Boolean(prefersReducedMotion);
}
