export default [
  {
    path: '/',
    component: '@/layouts/page-motion-layout',
    routes: [
      { path: '/reset-password', component: '@/modules/reset-password' },
      { path: '/403', component: '@/modules/error/forbidden' },
      { path: '/account', component: '@/modules/account' },
      { path: '/apps', component: '@/modules/apps' },
      { path: '/', redirect: '/account' },
      { path: '*', component: '@/modules/error/not-found' }
    ]
  }
];
