export default [
  {
    path: '/',
    component: '@/layouts/page-motion-layout',
    routes: [
      { path: '/login', component: '@/modules/login' },
      { path: '/authorize', component: '@/modules/authorize' },
      { path: '/reset-password', component: '@/modules/reset-password' },
      { path: '/', redirect: '/login' },
      { path: '*', redirect: '/' }
    ]
  }
];
