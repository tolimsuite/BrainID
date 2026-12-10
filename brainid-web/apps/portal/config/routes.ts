export default [
  { path: '/login', component: '@/modules/login' },
  { path: '/session-expired', component: '@/modules/session-expired' },
  { path: '/workplace', component: '@/modules/workplace' },
  { path: '/account', component: '@/modules/account' },
  { path: '/', redirect: '/workplace' },
  { path: '*', component: '@/modules/error/not-found' }
];
