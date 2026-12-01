<template>
  <div class="page">
    <h1 class="page-title">我的订单</h1>
    <el-tabs v-model="tab" @tab-change="load">
      <el-tab-pane label="我买到的" name="bought" />
      <el-tab-pane label="我卖出的" name="sold" />
    </el-tabs>

    <el-empty v-if="!loading && orders.length === 0" description="暂无订单" />
    <el-card v-for="o in orders" :key="o.id" shadow="never" class="order">
      <div class="row">
        <div>
          <div class="order-no">{{ o.productTitle || ('商品 #' + o.productId) }}</div>
          <div class="muted">订单号 {{ o.orderNo }} · 下单时间 {{ o.createdAt }}</div>
        </div>
        <el-tag :type="statusType(o.status)">{{ statusText(o.status) }}</el-tag>
      </div>
      <div class="row">
        <div class="amount">成交价 ¥{{ o.amount }}</div>
        <div class="actions">
          <el-button v-if="o.status === 0" size="small" type="primary" @click="finish(o)">确认完成</el-button>
          <el-button v-if="o.status === 0" size="small" @click="cancel(o)">取消</el-button>
          <el-button v-if="o.status === 1" size="small" type="success" plain @click="openReview(o)">评价</el-button>
          <el-button size="small" text @click="$router.push(`/products/${o.productId}`)">查看商品</el-button>
        </div>
      </div>
      <el-alert v-if="o.cancelReason" type="info" :closable="false" :title="`取消原因：${o.cancelReason}`" />
    </el-card>

    <el-dialog v-model="reviewVisible" title="评价交易" width="420px">
      <el-form label-width="70px">
        <el-form-item label="评分">
          <el-rate v-model="review.rating" />
        </el-form-item>
        <el-form-item label="内容">
          <el-input v-model="review.content" type="textarea" :rows="3" maxlength="500" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="reviewVisible = false">取消</el-button>
        <el-button type="primary" @click="submitReview">提交</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '../api/request'

const tab = ref('bought')
const orders = ref([])
const loading = ref(false)
const reviewVisible = ref(false)
const review = reactive({ orderId: null, rating: 5, content: '' })

const statusText = (s) => ({ 0: '待交易', 1: '已完成', 2: '已取消' }[s] || '未知')
const statusType = (s) => ({ 0: 'warning', 1: 'success', 2: 'info' }[s] || 'info')

async function load() {
  loading.value = true
  try {
    orders.value = await request.get(`/orders/${tab.value}`)
  } finally {
    loading.value = false
  }
}

async function finish(o) {
  await ElMessageBox.confirm('确认已完成当面交易？', '提示', { type: 'warning' })
  await request.post(`/orders/${o.id}/finish`)
  ElMessage.success('交易已完成')
  load()
}

async function cancel(o) {
  const { value } = await ElMessageBox.prompt('请填写取消原因（可留空）', '取消订单', {
    confirmButtonText: '确认取消',
    cancelButtonText: '返回',
    inputPlaceholder: '临时有事'
  })
  await request.post(`/orders/${o.id}/cancel`, null, { params: { reason: value || '' } })
  ElMessage.success('订单已取消')
  load()
}

function openReview(o) {
  review.orderId = o.id
  review.rating = 5
  review.content = ''
  reviewVisible.value = true
}

async function submitReview() {
  await request.post(`/orders/${review.orderId}/reviews`, {
    rating: review.rating,
    content: review.content
  })
  ElMessage.success('评价已提交')
  reviewVisible.value = false
}

onMounted(load)
</script>

<style scoped>
.order {
  margin-bottom: 12px;
}
.row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 10px;
}
.order-no {
  font-size: 14px;
  font-weight: 500;
}
.amount {
  font-size: 16px;
  color: #f56c6c;
  font-weight: 600;
}
.actions {
  display: flex;
  gap: 8px;
}
</style>
