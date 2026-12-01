<template>
  <div class="page">
    <h1 class="page-title">我的收藏</h1>
    <el-empty v-if="!loading && list.length === 0" description="还没有收藏任何商品">
      <el-button @click="$router.push('/')">去逛逛</el-button>
    </el-empty>
    <div v-else class="card-grid" v-loading="loading">
      <div v-for="p in list" :key="p.id" class="item">
        <ProductCard :product="p" />
        <el-button class="remove" size="small" text type="danger" @click="remove(p.id)">取消收藏</el-button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import request from '../api/request'
import ProductCard from '../components/ProductCard.vue'

const list = ref([])
const loading = ref(false)

async function load() {
  loading.value = true
  try {
    const data = await request.get('/favorites', { params: { page: 1, size: 100 } })
    list.value = data.records || []
  } finally {
    loading.value = false
  }
}

async function remove(id) {
  await request.delete(`/favorites/${id}`)
  ElMessage.success('已取消收藏')
  list.value = list.value.filter((p) => p.id !== id)
}

onMounted(load)
</script>

<style scoped>
.item {
  position: relative;
}
.remove {
  position: absolute;
  top: 8px;
  right: 8px;
  background: rgba(255, 255, 255, 0.9);
}
</style>
