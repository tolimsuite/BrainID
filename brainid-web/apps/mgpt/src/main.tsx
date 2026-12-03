import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';

import '@brainid/share-ui/globals.scss';

import { App } from './App';

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <App />
  </StrictMode>
);
