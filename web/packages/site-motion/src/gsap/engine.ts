import { useGSAP } from '@gsap/react';
import gsap from 'gsap';
import { Flip } from 'gsap/Flip';
import { ScrollTrigger } from 'gsap/ScrollTrigger';
import { SplitText } from 'gsap/SplitText';

import { GSAP_EASE, MOTION_DURATION } from '../tokens';

gsap.registerPlugin(useGSAP, ScrollTrigger, Flip, SplitText);
gsap.defaults({
  duration: MOTION_DURATION.slow,
  ease: GSAP_EASE.emphasized
});

export { Flip, ScrollTrigger, SplitText, gsap, useGSAP };
