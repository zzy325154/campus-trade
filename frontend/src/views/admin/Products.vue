<template>
  <div class="page">
    <h1 class="page-title">商品审核</h1>
    <div class="toolbar">
      <el-input v-model="keyword" placeholder="商品标题" clearable style="width: 200px" @keyup.enter="search" />
      <el-select v-model="status" placeholder="全部状态" clearable style="width: 160px" @change="search">
        <el-option label="在售" :value="0" />
        <el-option label="已售" :value="2" />
        <el-option label="已下架" :value="3" />
      </el-select>
      <el-button type="primary" @click="search">搜索</el-button>
    </div>

    <el-table :data="rows" v-loading="loading" size="small">
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="title" label="标题" min-width="200" />
      <el-table-column prop="price" label="价格" width="90" />
      <el-table-column prop="campus" label="校区" width="120" />
      <el-table-column prop="sellerId" label="卖家 ID" width="90" />
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag size="small" :type="statusType(row.status)">{{ statusText(row.status) }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="createdAt" label="发布时间" width="170" />
      <el-table-column label="操作" width="110">
        <template #default="{ row }">
          <el-button
            v-if="row.status === 0 || row.status === 1"
            size="small"
            type="danger"
            plain
            @click="audit(row, 3)"
          >下架</el-button>
          <el-button v-else-if="row.status === 3" size="small" type="success" plain @click="audit(row, 0)">
            恢复
          </el-button>
          <span v-else class="muted">已售</span>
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
const status = ref(null)
const keyword = ref('')
const loading = ref(false)

const statusText = (s) => ({ 0: '在售', 1: '已预订', 2: '已售', 3: '已下架' }[s] || '未知')
const statusType = (s) => ({ 0: 'success', 1: 'warning', 2: 'info', 3: 'danger' }[s] || 'info')

async function load() {
  loading.value = true
  try {
    const data = await request.get('/admin/products', {
      params: { page: page.value, size, status: status.value ?? undefined, keyword: keyword.value || undefined }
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

async function audit(row, next) {
  await ElMessageBox.confirm(
    next === 3 ? `确认下架「${row.title}」？` : `确认恢复上架「${row.title}」？`,
    '提示',
    { type: 'warning' }
  )
  await request.put(`/admin/products/${row.id}/status`, null, { params: { status: next } })
  ElMessage.success('操作成功')
  load()
}

onMounted(load)
</script>
