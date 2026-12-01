<template>
  <div class="page">
    <h1 class="page-title">操作日志</h1>
    <div class="toolbar">
      <el-select v-model="action" placeholder="全部操作" clearable style="width: 200px" @change="search">
        <el-option label="封禁/解封用户" value="USER_STATUS" />
        <el-option label="商品审核" value="PRODUCT_AUDIT" />
        <el-option label="举报处理" value="REPORT_HANDLE" />
      </el-select>
      <el-button @click="search">刷新</el-button>
    </div>

    <el-table :data="rows" v-loading="loading" size="small">
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="userId" label="操作人" width="100" />
      <el-table-column prop="action" label="操作类型" width="160" />
      <el-table-column prop="detail" label="详情" min-width="240" />
      <el-table-column prop="createdAt" label="时间" width="180" />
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
import request from '../../api/request'

const rows = ref([])
const total = ref(0)
const page = ref(1)
const size = 20
const loading = ref(false)
const action = ref('')

async function load() {
  loading.value = true
  try {
    const data = await request.get('/admin/logs', {
      params: { page: page.value, size, action: action.value || undefined }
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

onMounted(load)
</script>
