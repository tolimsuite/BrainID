export default [
  { path: '/login', component: '@/modules/login' },
  { path: '/reset-password', component: '@/modules/reset-password' },
  { path: '/', redirect: '/login' },
  { path: '*', redirect: '/' }
];
