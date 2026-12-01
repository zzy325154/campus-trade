<template>
  <div class="page">
    <h1 class="page-title">后台概览</h1>

    <div class="stats">
      <el-card shadow="never" class="stat">
        <div class="stat-value">{{ overview.userCount ?? '—' }}</div>
        <div class="muted">用户总数</div>
      </el-card>
      <el-card shadow="never" class="stat">
        <div class="stat-value">{{ overview.onSaleCount ?? '—' }}</div>
        <div class="muted">在售商品</div>
      </el-card>
      <el-card shadow="never" class="stat">
        <div class="stat-value">{{ overview.orderCount ?? '—' }}</div>
        <div class="muted">订单总数</div>
      </el-card>
      <el-card shadow="never" class="stat">
        <div class="stat-value">{{ overview.finishedCount ?? '—' }}</div>
        <div class="muted">已完成订单</div>
      </el-card>
      <el-card shadow="never" class="stat">
        <div class="stat-value warn">{{ overview.pendingReportCount ?? '—' }}</div>
        <div class="muted">待处理举报</div>
      </el-card>
    </div>

    <div class="panels">
      <el-card shadow="never">
        <div class="section-title">近 30 天订单量</div>
        <el-empty v-if="trend.length === 0" description="暂无数据" :image-size="60" />
        <div v-else class="chart">
          <div
            v-for="d in trend"
            :key="d.day"
            class="bar"
            :style="{ height: barHeight(d.count) }"
            :title="`${d.day}：${d.count} 单`"
          />
        </div>
        <div class="chart-axis" v-if="trend.length">
          <span>{{ trend[0].day.slice(5) }}</span>
          <span>{{ trend[trend.length - 1].day.slice(5) }}</span>
        </div>
      </el-card>

      <el-card shadow="never">
        <div class="section-title">热门品类</div>
        <el-table :data="categories" size="small" height="280">
          <el-table-column prop="category" label="品类" />
          <el-table-column prop="count" label="在售数" width="100" />
        </el-table>
      </el-card>

      <el-card shadow="never">
        <div class="section-title">活跃卖家</div>
        <el-table :data="sellers" size="small" height="280">
          <el-table-column prop="nickname" label="卖家" />
          <el-table-column prop="count" label="成交笔数" width="110" />
        </el-table>
      </el-card>
    </div>

    <div class="links">
      <el-button @click="$router.push('/admin/users')">用户管理</el-button>
      <el-button @click="$router.push('/admin/products')">商品审核</el-button>
      <el-button @click="$router.push('/admin/reports')">举报处理</el-button>
      <el-button @click="$router.push('/admin/logs')">操作日志</el-button>
    </div>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import request from '../../api/request'

const overview = ref({})
const trend = ref([])
const categories = ref([])
const sellers = ref([])

const maxCount = computed(() => Math.max(1, ...trend.value.map((d) => Number(d.count) || 0)))
const barHeight = (count) => `${Math.max(6, (Number(count) / maxCount.value) * 100)}%`

onMounted(async () => {
  overview.value = await request.get('/admin/stats/overview')
  trend.value = await request.get('/admin/stats/trend')
  categories.value = await request.get('/admin/stats/categories')
  sellers.value = await request.get('/admin/stats/active-sellers')
})
</script>

<style scoped>
.stats {
  display: grid;
  grid-template-columns: repeat(5, 1fr);
  gap: 12px;
  margin-bottom: 16px;
}
.stat {
  text-align: center;
}
.stat-value {
  font-size: 26px;
  font-weight: 700;
  color: #409eff;
}
.stat-value.warn {
  color: #e6a23c;
}
.panels {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 12px;
}
.section-title {
  font-weight: 600;
  margin-bottom: 10px;
}
.links {
  margin-top: 16px;
}
.chart {
  height: 240px;
  display: flex;
  align-items: flex-end;
  gap: 4px;
  padding: 8px 4px 0;
  border-bottom: 1px solid #ebeef5;
}
.bar {
  flex: 1;
  min-width: 4px;
  background: linear-gradient(180deg, #79bbff, #409eff);
  border-radius: 2px 2px 0 0;
  transition: opacity 0.2s;
}
.bar:hover {
  opacity: 0.75;
}
.chart-axis {
  display: flex;
  justify-content: space-between;
  font-size: 12px;
  color: #909399;
  margin-top: 6px;
}
@media (max-width: 1000px) {
  .stats {
    grid-template-columns: repeat(2, 1fr);
  }
  .panels {
    grid-template-columns: 1fr;
  }
}
</style>
