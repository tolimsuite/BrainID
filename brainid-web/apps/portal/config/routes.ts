export default [
  { path: '/login', component: '@/modules/login' },
  { path: '/session-expired', component: '@/modules/session-expired' },
  { path: '/account', component: '@/modules/account' },
  { path: '/', redirect: '/account' },
  { path: '*', component: '@/modules/error/not-found' }
];
