export default [
  { path: '/login', component: '@/modules/login' },
  { path: '/session-expired', component: '@/modules/session-expired' },
  {
    path: '/',
    component: '@/layouts/basic-layout',
    routes: [
      { path: '/', redirect: '/welcome' },
      { path: '/welcome', component: '@/modules/welcome' },
      { path: '/dashboard', component: '@/modules/placeholder' },
      { path: '/account', redirect: '/account/user' },
      { path: '/account/user', component: '@/modules/placeholder' },
      { path: '/account/user-group', component: '@/modules/placeholder' },
      { path: '/account/identity-source', component: '@/modules/placeholder' },
      { path: '/authn/identity_provider', component: '@/modules/placeholder' },
      { path: '/app', redirect: '/app/list' },
      { path: '/app/list', component: '@/modules/placeholder' },
      { path: '/app/group', component: '@/modules/placeholder' },
      { path: '/audit', component: '@/modules/placeholder' },
      { path: '/security', redirect: '/security/setting' },
      { path: '/security/setting', component: '@/modules/placeholder' },
      { path: '/security/password-policy', component: '@/modules/placeholder' },
      { path: '/security/administrator', component: '@/modules/placeholder' },
      { path: '/setting', redirect: '/setting/message' },
      { path: '/setting/message', component: '@/modules/placeholder' },
      { path: '/setting/geoip', component: '@/modules/placeholder' },
      { path: '/setting/storage', component: '@/modules/placeholder' },
      { path: '/monitor', redirect: '/monitor/session' },
      { path: '/monitor/session', component: '@/modules/placeholder' },
      { path: '/user/profile', component: '@/modules/placeholder' }
    ]
  },
  { path: '*', component: '@/modules/error/not-found' }
];
