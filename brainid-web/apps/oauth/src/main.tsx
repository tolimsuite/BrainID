import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';

import brandIcon from '@brand-assets/BrainID.svg';

import '@brainid/share-ui/globals.scss';

import { App } from './App';

const iconLink = document.createElement('link');
iconLink.rel = 'icon';
iconLink.type = 'image/svg+xml';
iconLink.href = brandIcon;
document.head.appendChild(iconLink);

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <App />
  </StrictMode>
);
