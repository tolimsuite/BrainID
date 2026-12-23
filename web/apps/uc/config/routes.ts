export default [
  { path: '/reset-password', component: '@/modules/reset-password' },
  { path: '/403', component: '@/modules/error/forbidden' },
  { path: '/account', component: '@/modules/account' },
  { path: '/', redirect: '/account' },
  { path: '*', component: '@/modules/error/not-found' }
];
