<template>
  <div class="page">
    <div class="head">
      <h1 class="page-title">我的发布</h1>
      <el-button type="primary" @click="$router.push('/publish')">发布新商品</el-button>
    </div>

    <el-empty v-if="!loading && list.length === 0" description="还没有发布过商品" />
    <el-table v-else :data="list" v-loading="loading" size="small">
      <el-table-column label="商品" min-width="260">
        <template #default="{ row }">
          <div class="cell">
            <img v-if="row.cover" :src="row.cover" class="thumb" />
            <div v-else class="thumb empty">无图</div>
            <div>
              <div class="title" @click="$router.push(`/products/${row.id}`)">{{ row.title }}</div>
              <div class="muted">¥{{ row.price }} · {{ row.campus || '校内' }}</div>
            </div>
          </div>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="110">
        <template #default="{ row }">
          <el-tag size="small" :type="statusType(row.status)">{{ statusText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="viewCount" label="浏览" width="80" />
      <el-table-column prop="favoriteCount" label="收藏" width="80" />
      <el-table-column prop="createdAt" label="发布时间" width="170" />
      <el-table-column label="操作" width="150">
        <template #default="{ row }">
          <el-button size="small" text @click="$router.push(`/products/${row.id}`)">查看</el-button>
          <el-button
            v-if="row.status === 0"
            size="small"
            text
            type="danger"
            @click="offline(row)"
          >下架</el-button>
          <el-button
            v-if="row.status === 3"
            size="small"
            text
            type="success"
            @click="online(row)"
          >重新上架</el-button>
        </template>
      </el-table-column>
    </el-table>

    <div class="pager" v-if="total > size">
      <el-pagination
        layout="prev, pager, next, total"
        :total="total"
        :page-size="size"
        :current-page="page"
        @current-change="onPage"
      />
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import request from '../api/request'

const list = ref([])
const total = ref(0)
const page = ref(1)
const size = 20
const loading = ref(false)

const statusText = (s) => ({ 0: '在售', 1: '已预订', 2: '已售', 3: '已下架' }[s] || '未知')
const statusType = (s) => ({ 0: 'success', 1: 'warning', 2: 'info', 3: 'danger' }[s] || 'info')

async function load() {
  loading.value = true
  try {
    const data = await request.get('/products/mine', { params: { page: page.value, size } })
    list.value = data.records || []
    total.value = data.total || 0
  } finally {
    loading.value = false
  }
}

function onPage(p) {
  page.value = p
  load()
}

async function offline(row) {
  await ElMessageBox.confirm(`确认下架「${row.title}」？`, '提示', { type: 'warning' })
  await request.post(`/products/${row.id}/offline`)
  ElMessage.success('已下架')
  load()
}

async function online(row) {
  await request.post(`/products/${row.id}/online`)
  ElMessage.success('已重新上架')
  load()
}

onMounted(load)
</script>

<style scoped>
.head {
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.cell {
  display: flex;
  gap: 12px;
  align-items: center;
}
.thumb {
  width: 56px;
  height: 56px;
  border-radius: 4px;
  object-fit: cover;
  background: #f5f7fa;
}
.thumb.empty {
  display: flex;
  align-items: center;
  justify-content: center;
  color: #c0c4cc;
  font-size: 12px;
}
.title {
  cursor: pointer;
}
.title:hover {
  color: #409eff;
}
</style>
