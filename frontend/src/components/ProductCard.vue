<template>
  <el-card shadow="hover" class="product-card" @click="$router.push(`/products/${product.id}`)">
    <div class="cover">
      <img v-if="cover" :src="cover" :alt="product.title" loading="lazy" />
      <div v-else class="placeholder">暂无图片</div>
    </div>
    <div class="body">
      <div class="title">{{ product.title }}</div>
      <div class="meta">
        <span class="price">¥{{ product.price }}</span>
        <span class="muted">{{ product.campus || '校内' }}</span>
      </div>
      <div class="tags">
        <el-tag v-if="product.conditionLevel" size="small" type="info">
          {{ conditionText }}
        </el-tag>
        <span class="muted">{{ product.viewCount }} 浏览</span>
      </div>
    </div>
  </el-card>
</template>

<script setup>
import { computed } from 'vue'

const props = defineProps({
  product: { type: Object, required: true }
})

const cover = computed(() => props.product.cover || '')
const conditionText = computed(() => {
  const map = { 1: '全新', 2: '九成新', 3: '八成新', 4: '六成新', 5: '有使用痕迹' }
  return map[props.product.conditionLevel] || ''
})
</script>

<style scoped>
.product-card {
  cursor: pointer;
  padding: 0;
}
.cover {
  height: 160px;
  background: #f5f7fa;
  border-radius: 4px;
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: center;
}
.cover img {
  width: 100%;
  height: 100%;
  object-fit: cover;
}
.placeholder {
  color: #c0c4cc;
  font-size: 13px;
}
.body {
  padding-top: 10px;
}
.title {
  font-size: 14px;
  font-weight: 500;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.meta {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: 8px;
}
.tags {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-top: 8px;
}
</style>
