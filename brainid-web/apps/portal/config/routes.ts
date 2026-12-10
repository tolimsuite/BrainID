export default [
  { path: '/login', component: '@/modules/login' },
  { path: '/', component: '@/modules/home' },
  { path: '*', component: '@/modules/error/not-found' }
];
