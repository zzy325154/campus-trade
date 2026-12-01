<template>
  <div class="page">
    <h1 class="page-title">举报处理</h1>
    <div class="toolbar">
      <el-select v-model="status" placeholder="全部" clearable style="width: 160px" @change="search">
        <el-option label="待处理" :value="0" />
        <el-option label="已成立" :value="1" />
        <el-option label="已驳回" :value="2" />
      </el-select>
      <el-button @click="search">刷新</el-button>
    </div>

    <el-table :data="rows" v-loading="loading" size="small">
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column label="对象" min-width="180">
        <template #default="{ row }">
          {{ row.targetType === 1 ? '商品' : '用户' }}：{{ row.targetLabel || ('#' + row.targetId) }}
        </template>
      </el-table-column>
      <el-table-column prop="reason" label="理由" min-width="200" />
      <el-table-column prop="reporterId" label="举报人" width="90" />
      <el-table-column prop="createdAt" label="时间" width="170" />
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag size="small" :type="statusType(row.status)">{{ statusText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="处理" width="160">
        <template #default="{ row }">
          <template v-if="row.status === 0">
            <el-button size="small" type="danger" plain @click="handle(row, 1)">成立</el-button>
            <el-button size="small" plain @click="handle(row, 2)">驳回</el-button>
          </template>
          <span v-else class="muted">已处理</span>
        </template>
      </el-table-column>
    </el-table>

    <div class="pager">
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
import request from '../../api/request'

const rows = ref([])
const total = ref(0)
const page = ref(1)
const size = 20
const status = ref(0)
const loading = ref(false)

const statusText = (s) => ({ 0: '待处理', 1: '已成立', 2: '已驳回' }[s] || '未知')
const statusType = (s) => ({ 0: 'warning', 1: 'danger', 2: 'info' }[s] || 'info')

async function load() {
  loading.value = true
  try {
    const data = await request.get('/admin/reports', {
      params: { page: page.value, size, status: status.value ?? undefined }
    })
    rows.value = data.records || []
    total.value = data.total || 0
  } finally {
    loading.value = false
  }
}

function search() {
  page.value = 1
  load()
}

function onPage(p) {
  page.value = p
  load()
}

async function handle(row, result) {
  const text = result === 1
    ? '判定成立后，商品会被下架或用户被扣分，确认？'
    : '确认驳回该举报？'
  await ElMessageBox.confirm(text, '提示', { type: 'warning' })
  await request.put(`/admin/reports/${row.id}/handle`, null, { params: { result } })
  ElMessage.success('已处理')
  load()
}

onMounted(load)
</script>
