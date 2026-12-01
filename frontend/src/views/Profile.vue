<template>
  <div class="page">
    <h1 class="page-title">我的资料</h1>
    <div class="grid">
      <el-card shadow="never">
        <div class="profile-head">
          <el-avatar :size="56">{{ (store.profile?.nickname || '同')[0] }}</el-avatar>
          <div>
            <div class="nickname">{{ store.profile?.nickname }}</div>
            <div class="muted">用户 ID：{{ store.profile?.userId }}</div>
          </div>
        </div>

        <div class="credit" v-if="credit">
          <div class="score">{{ credit.score }}</div>
          <el-tag :type="tagType">{{ credit.level }}</el-tag>
        </div>

        <div class="indicators" v-if="credit">
          <div class="indicator" v-for="item in indicatorList" :key="item.key">
            <div class="indicator-head">
              <span>{{ item.label }}</span>
              <span class="muted">{{ (item.value * 100).toFixed(0) }}%</span>
            </div>
            <el-progress :percentage="Math.round(item.value * 100)" :show-text="false" :stroke-width="8" />
          </div>
        </div>
        <p class="muted tip">信用分由完成率、评价、举报与活跃度加权计算，低于 60 分将限制发布与发言。</p>
      </el-card>

      <el-card shadow="never">
        <div class="section-title">收到的评价</div>
        <el-empty v-if="reviews.length === 0" description="暂无评价" :image-size="60" />
        <div class="review" v-for="r in reviews" :key="r.id">
          <el-rate :model-value="r.rating" disabled size="small" />
          <div class="review-text">{{ r.content || '未填写内容' }}</div>
          <div class="muted">{{ r.createdAt }}</div>
        </div>

        <div class="section-title logs-title">信用变动</div>
        <el-empty v-if="logs.length === 0" description="暂无变动记录" :image-size="60" />
        <div class="log" v-for="l in logs" :key="l.id">
          <span class="log-reason">{{ l.reason }}</span>
          <span class="log-delta" :class="l.delta >= 0 ? 'up' : 'down'">
            {{ l.delta >= 0 ? '+' : '' }}{{ l.delta }}
          </span>
          <span class="muted">{{ l.balance }} 分 · {{ l.createdAt }}</span>
        </div>
      </el-card>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import request from '../api/request'
import { useUserStore } from '../stores/user'

const store = useUserStore()
const credit = ref(null)
const reviews = ref([])
const logs = ref([])

const tagType = computed(() => {
  const s = credit.value?.score ?? 0
  if (s >= 90) return 'success'
  if (s >= 80) return 'primary'
  if (s >= 70) return 'warning'
  return 'danger'
})

const indicatorList = computed(() => {
  const x = credit.value?.indicators
  if (!x) return []
  return [
    { key: 'completionRate', label: '交易完成率', value: x.completionRate },
    { key: 'reviewScore', label: '评价得分', value: x.reviewScore },
    { key: 'reportScore', label: '举报情况', value: x.reportScore },
    { key: 'activity', label: '账号活跃度', value: x.activity }
  ]
})

onMounted(async () => {
  credit.value = await request.get('/credit/me')
  store.updateScore(credit.value.score)
  const data = await request.get(`/users/${store.profile.userId}/reviews`, { params: { page: 1, size: 10 } })
  reviews.value = data.records || []
  const logPage = await request.get('/credit/logs', { params: { page: 1, size: 10 } })
  logs.value = logPage.records || []
})
</script>

<style scoped>
.grid {
  display: grid;
  grid-template-columns: 380px 1fr;
  gap: 16px;
}
.profile-head {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-bottom: 20px;
}
.nickname {
  font-size: 17px;
  font-weight: 600;
}
.credit {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 16px;
}
.score {
  font-size: 36px;
  font-weight: 700;
  color: #409eff;
}
.indicators {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.indicator-head {
  display: flex;
  justify-content: space-between;
  font-size: 13px;
  margin-bottom: 4px;
}
.tip {
  margin-top: 16px;
}
.section-title {
  font-weight: 600;
  margin-bottom: 12px;
}
.review {
  padding: 12px 0;
  border-bottom: 1px solid #f2f6fc;
}
.review-text {
  margin: 6px 0;
  color: #606266;
}
.logs-title {
  margin-top: 20px;
}
.log {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 8px 0;
  border-bottom: 1px solid #f2f6fc;
  font-size: 13px;
}
.log-reason {
  width: 90px;
  color: #606266;
}
.log-delta.up {
  color: #67c23a;
}
.log-delta.down {
  color: #f56c6c;
}
.log .muted {
  margin-left: auto;
}
@media (max-width: 900px) {
  .grid {
    grid-template-columns: 1fr;
  }
}
</style>
