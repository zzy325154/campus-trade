<template>
  <div class="page" v-loading="loading">
    <el-button text class="back" @click="$router.back()">← 返回</el-button>
    <el-card v-if="product" shadow="never">
      <div class="detail">
        <div class="gallery">
          <el-carousel v-if="images.length" height="360px">
            <el-carousel-item v-for="(img, i) in images" :key="img.id">
              <el-image
                :src="img.url"
                fit="contain"
                class="carousel-img"
                :preview-src-list="imageUrls"
                :initial-index="i"
                preview-teleported
              />
            </el-carousel-item>
          </el-carousel>
          <div v-else class="empty-img">暂无图片</div>
        </div>

        <div class="info">
          <h2 class="title">{{ product.title }}</h2>
          <div class="price-row">
            <span class="price big">¥{{ product.price }}</span>
            <span v-if="product.originalPrice" class="muted origin">原价 ¥{{ product.originalPrice }}</span>
          </div>

          <el-descriptions :column="1" size="small" class="desc">
            <el-descriptions-item label="成色">{{ conditionText }}</el-descriptions-item>
            <el-descriptions-item label="校区">{{ product.campus || '未填写' }}</el-descriptions-item>
            <el-descriptions-item label="交易地点">{{ product.tradeLocation || '面议' }}</el-descriptions-item>
            <el-descriptions-item label="浏览量">{{ product.viewCount }}</el-descriptions-item>
            <el-descriptions-item label="卖家">
              {{ seller?.nickname || ('用户 ' + product.sellerId) }}
            </el-descriptions-item>
            <el-descriptions-item label="卖家信用">
              <el-tag v-if="sellerCredit" :type="creditType" size="small">
                {{ sellerCredit.score }} 分 · {{ sellerCredit.level }}
              </el-tag>
              <span v-else class="muted">—</span>
            </el-descriptions-item>
          </el-descriptions>

          <p class="description">{{ product.description || '卖家没有填写描述' }}</p>

          <div class="actions">
            <el-button type="primary" size="large" :disabled="product.status !== 0" :loading="buying" @click="buy">
              立即购买
            </el-button>
            <el-button size="large" @click="contact">联系卖家</el-button>
            <el-button size="large" :loading="favoriting" @click="toggleFavorite">
              {{ favorited ? '取消收藏' : '收藏' }}
            </el-button>
            <el-button size="large" type="danger" plain @click="reportVisible = true">举报</el-button>
          </div>
        </div>
      </div>
    </el-card>

    <el-card v-if="product" shadow="never" class="reviews-card">
      <div class="reviews-head">
        <span class="section-title">卖家收到的评价</span>
        <span class="muted" v-if="sellerReviews.length">最近 {{ sellerReviews.length }} 条</span>
      </div>
      <el-empty v-if="sellerReviews.length === 0" description="暂无评价" :image-size="60" />
      <div v-for="r in sellerReviews" :key="r.id" class="review">
        <el-rate :model-value="r.rating" disabled size="small" />
        <span class="review-text">{{ r.content || '未填写内容' }}</span>
        <span class="muted">{{ r.createdAt }}</span>
      </div>
    </el-card>

    <el-card v-if="otherListings.length" shadow="never" class="reviews-card">
      <div class="reviews-head">
        <span class="section-title">{{ seller?.nickname || '卖家' }}的其他在售</span>
      </div>
      <div class="mini-grid">
        <div v-for="p in otherListings" :key="p.id" class="mini" @click="goProduct(p.id)">
          <img v-if="p.cover" :src="p.cover" class="mini-img" />
          <div v-else class="mini-img empty">无图</div>
          <div class="mini-title">{{ p.title }}</div>
          <div class="price">¥{{ p.price }}</div>
        </div>
      </div>
    </el-card>

    <el-dialog v-model="reportVisible" title="举报商品" width="420px">
      <el-input v-model="reportReason" type="textarea" :rows="3" placeholder="请说明举报理由" />
      <template #footer>
        <el-button @click="reportVisible = false">取消</el-button>
        <el-button type="primary" @click="submitReport">提交</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '../api/request'

const route = useRoute()
const router = useRouter()
const product = ref(null)
const images = ref([])
const favorited = ref(false)
const sellerCredit = ref(null)
const seller = ref(null)
const sellerReviews = ref([])
const otherListings = ref([])
const buying = ref(false)
const favoriting = ref(false)

const imageUrls = computed(() => images.value.map((i) => i.url))
const loading = ref(false)
const reportVisible = ref(false)
const reportReason = ref('')

const conditionText = computed(() => {
  const map = { 1: '全新', 2: '九成新', 3: '八成新', 4: '六成新', 5: '有使用痕迹' }
  return map[product.value?.conditionLevel] || '未填写'
})
const creditType = computed(() => {
  const score = sellerCredit.value?.score ?? 0
  if (score >= 90) return 'success'
  if (score >= 60) return 'warning'
  return 'danger'
})

async function load() {
  loading.value = true
  try {
    const id = route.params.id
    product.value = await request.get(`/products/${id}`)
    images.value = await request.get(`/products/${id}/images`)
    const favorites = await request.get('/favorites', { params: { page: 1, size: 100 } })
    favorited.value = (favorites.records || []).some((p) => p.id === product.value.id)
    try {
      sellerCredit.value = await request.get(`/credit/users/${product.value.sellerId}`)
      seller.value = await request.get(`/users/${product.value.sellerId}/brief`)
      const rs = await request.get(`/users/${product.value.sellerId}/reviews`, {
        params: { page: 1, size: 3 }
      })
      sellerReviews.value = rs.records || []
      const more = await request.get('/products', {
        params: { sellerId: product.value.sellerId, page: 1, size: 6 }
      })
      otherListings.value = (more.records || []).filter((p) => p.id !== product.value.id).slice(0, 4)
    } catch (e) {
      sellerCredit.value = null
    }
  } finally {
    loading.value = false
  }
}

async function buy() {
  await ElMessageBox.confirm(`确认购买「${product.value.title}」？下单后请与卖家当面交易。`, '确认下单', {
    confirmButtonText: '确认',
    cancelButtonText: '再想想'
  })
  buying.value = true
  try {
    const token = crypto.randomUUID()
    await request.post('/orders', { productId: product.value.id, idempotentToken: token })
    ElMessage.success('下单成功')
    router.push('/orders')
  } finally {
    buying.value = false
  }
}

function contact() {
  router.push({ path: '/messages', query: { to: product.value.sellerId, productId: product.value.id } })
}

async function toggleFavorite() {
  favoriting.value = true
  try {
    if (favorited.value) {
      await request.delete(`/favorites/${product.value.id}`)
      favorited.value = false
      ElMessage.success('已取消收藏')
    } else {
      await request.post(`/favorites/${product.value.id}`)
      favorited.value = true
      ElMessage.success('已收藏')
    }
  } finally {
    favoriting.value = false
  }
}

async function submitReport() {
  if (!reportReason.value.trim()) {
    ElMessage.warning('请填写举报理由')
    return
  }
  await request.post('/reports', {
    targetType: 1,
    targetId: product.value.id,
    reason: reportReason.value.trim()
  })
  ElMessage.success('举报已提交')
  reportVisible.value = false
  reportReason.value = ''
}

function goProduct(id) {
  if (id === product.value?.id) return
  router.push(`/products/${id}`)
}

onMounted(load)
watch(() => route.params.id, (v) => { if (v) load() })
</script>

<style scoped>
.detail {
  display: grid;
  grid-template-columns: 480px 1fr;
  gap: 32px;
}
.gallery {
  background: #f5f7fa;
  border-radius: 6px;
  overflow: hidden;
}
.carousel-img {
  width: 100%;
  height: 360px;
  object-fit: contain;
}
.empty-img {
  height: 360px;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #c0c4cc;
}
.title {
  margin: 0 0 12px;
  font-size: 22px;
}
.price.big {
  font-size: 28px;
}
.origin {
  margin-left: 10px;
  text-decoration: line-through;
}
.desc {
  margin: 16px 0;
}
.description {
  color: #606266;
  line-height: 1.7;
  white-space: pre-wrap;
}
.actions {
  margin-top: 20px;
  display: flex;
  gap: 12px;
}
.back {
  margin-bottom: 12px;
}
.reviews-card {
  margin-top: 16px;
}
.reviews-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 8px;
}
.section-title {
  font-weight: 600;
}
.review {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 8px 0;
  border-bottom: 1px solid #f2f6fc;
}
.review-text {
  flex: 1;
  color: #606266;
}
.mini-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 12px;
}
.mini {
  cursor: pointer;
}
.mini-img {
  width: 100%;
  height: 110px;
  object-fit: cover;
  border-radius: 4px;
  background: #f5f7fa;
}
.mini-img.empty {
  display: flex;
  align-items: center;
  justify-content: center;
  color: #c0c4cc;
  font-size: 12px;
}
.mini-title {
  font-size: 13px;
  margin-top: 6px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
@media (max-width: 800px) {
  .mini-grid {
    grid-template-columns: repeat(2, 1fr);
  }
}
@media (max-width: 900px) {
  .detail {
    grid-template-columns: 1fr;
  }
}
</style>
