<template>
  <div class="layout">
    <header class="topbar">
      <div class="inner">
        <router-link to="/" class="brand">校园二手</router-link>
        <nav class="nav">
          <router-link to="/" class="nav-item">首页</router-link>
          <router-link to="/publish" class="nav-item">发布</router-link>
          <router-link to="/favorites" class="nav-item">收藏</router-link>
          <router-link to="/orders" class="nav-item">订单</router-link>
          <router-link to="/messages" class="nav-item">消息</router-link>
          <router-link v-if="isAdmin" to="/admin" class="nav-item">后台</router-link>
        </nav>
        <div class="user">
          <span class="score">信用 {{ score }}</span>
          <el-dropdown @command="onCommand">
            <span class="nickname">{{ nickname }} <el-icon><ArrowDown /></el-icon></span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="profile">我的资料</el-dropdown-item>
                <el-dropdown-item command="mine">我的发布</el-dropdown-item>
                <el-dropdown-item v-if="isAdmin" command="admin">后台管理</el-dropdown-item>
                <el-dropdown-item divided command="logout">退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </div>
    </header>
    <main>
      <router-view />
    </main>
  </div>
</template>

<script setup>
import { computed, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ArrowDown } from '@element-plus/icons-vue'
import { useUserStore } from '../stores/user'
import request from '../api/request'

const router = useRouter()
const store = useUserStore()
const nickname = computed(() => store.profile?.nickname || '同学')
const score = computed(() => store.profile?.creditScore ?? '—')
const isAdmin = computed(() => store.profile?.role === 1)

onMounted(async () => {
  try {
    const data = await request.get('/credit/me')
    store.updateScore(data.score)
  } catch (e) {
    /* 未登录或网络异常时保持本地缓存 */
  }
})

function onCommand(cmd) {
  if (cmd === 'logout') {
    store.logout()
    router.push('/login')
    return
  }
  if (cmd === 'profile') {
    router.push('/profile')
    return
  }
  if (cmd === 'mine') {
    router.push('/my-products')
    return
  }
  router.push('/admin')
}
</script>

<style scoped>
.topbar {
  background: #fff;
  border-bottom: 1px solid #ebeef5;
  position: sticky;
  top: 0;
  z-index: 10;
}
.inner {
  max-width: 1200px;
  margin: 0 auto;
  height: 60px;
  padding: 0 20px;
  display: flex;
  align-items: center;
  gap: 32px;
}
.brand {
  font-size: 18px;
  font-weight: 700;
  color: #409eff;
  text-decoration: none;
}
.nav {
  display: flex;
  gap: 8px;
  flex: 1;
}
.nav-item {
  padding: 6px 12px;
  border-radius: 6px;
  color: #606266;
  text-decoration: none;
  font-size: 14px;
}
.nav-item:hover {
  background: #f5f7fa;
}
.nav-item.router-link-active {
  color: #409eff;
  background: #ecf5ff;
}
.user {
  display: flex;
  align-items: center;
  gap: 16px;
}
.score {
  font-size: 13px;
  color: #67c23a;
  background: #f0f9eb;
  padding: 4px 10px;
  border-radius: 12px;
}
.nickname {
  cursor: pointer;
  font-size: 14px;
  display: inline-flex;
  align-items: center;
  gap: 4px;
}
</style>
