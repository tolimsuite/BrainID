export default [
  { path: '/login', component: '@/modules/login' },
  { path: '/reset-password', component: '@/modules/reset-password' },
  { path: '/session-expired', component: '@/modules/session-expired' },
  { path: '/account', component: '@/modules/account' },
  { path: '/', redirect: '/account' },
  { path: '*', component: '@/modules/error/not-found' }
];
