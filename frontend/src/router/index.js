import { createRouter, createWebHistory } from 'vue-router'

const routes = [
  { path: '/login', name: 'login', component: () => import('../views/Login.vue') },
  { path: '/register', name: 'register', component: () => import('../views/Register.vue') },
  {
    path: '/',
    component: () => import('../layouts/MainLayout.vue'),
    meta: { auth: true },
    children: [
      { path: '', name: 'home', component: () => import('../views/ProductList.vue') },
      { path: 'products/:id', name: 'product', component: () => import('../views/ProductDetail.vue') },
      { path: 'publish', name: 'publish', component: () => import('../views/Publish.vue') },
      { path: 'favorites', name: 'favorites', component: () => import('../views/Favorites.vue') },
      { path: 'my-products', name: 'myProducts', component: () => import('../views/MyProducts.vue') },
      { path: 'orders', name: 'orders', component: () => import('../views/Orders.vue') },
      { path: 'messages', name: 'messages', component: () => import('../views/Messages.vue') },
      { path: 'profile', name: 'profile', component: () => import('../views/Profile.vue') },
      { path: 'admin', name: 'admin', component: () => import('../views/admin/Dashboard.vue') },
      { path: 'admin/users', name: 'adminUsers', component: () => import('../views/admin/Users.vue') },
      { path: 'admin/products', name: 'adminProducts', component: () => import('../views/admin/Products.vue') },
      { path: 'admin/reports', name: 'adminReports', component: () => import('../views/admin/Reports.vue') },
      { path: 'admin/logs', name: 'adminLogs', component: () => import('../views/admin/Logs.vue') }
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: '/' }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior: () => ({ top: 0 })
})

router.beforeEach((to) => {
  const token = localStorage.getItem('token')
  if (to.meta.auth && !token) {
    return { name: 'login', query: { redirect: to.fullPath } }
  }
  if ((to.name === 'login' || to.name === 'register') && token) {
    return { name: 'home' }
  }
  return true
})

const TITLES = {
  home: '首页',
  product: '商品详情',
  publish: '发布闲置',
  favorites: '我的收藏',
  myProducts: '我的发布',
  orders: '我的订单',
  messages: '站内消息',
  profile: '我的资料',
  admin: '后台概览',
  adminUsers: '用户管理',
  adminProducts: '商品审核',
  adminReports: '举报处理',
  adminLogs: '操作日志',
  login: '登录',
  register: '注册'
}

router.afterEach((to) => {
  const t = TITLES[to.name]
  document.title = t ? `${t} · 校园二手交易平台` : '校园二手交易平台'
})

export default router
