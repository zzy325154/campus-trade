<template>
  <div class="page">
    <h1 class="page-title">校园闲置</h1>

    <div class="toolbar">
      <el-input v-model="filters.keyword" placeholder="搜索商品标题" clearable style="width: 220px" @keyup.enter="search" />
      <el-select v-model="filters.categoryId" placeholder="全部分类" clearable style="width: 150px">
        <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
      </el-select>
      <el-input-number v-model="filters.minPrice" :min="0" :controls="false" placeholder="最低价" style="width: 110px" />
      <span class="muted">—</span>
      <el-input-number v-model="filters.maxPrice" :min="0" :controls="false" placeholder="最高价" style="width: 110px" />
      <el-input v-model="filters.campus" placeholder="校区" clearable style="width: 130px" />
      <el-select v-model="filters.sort" placeholder="排序" style="width: 130px">
        <el-option label="最新发布" value="" />
        <el-option label="价格从低到高" value="price_asc" />
        <el-option label="价格从高到低" value="price_desc" />
      </el-select>
      <el-button type="primary" @click="search">搜索</el-button>
      <el-button @click="reset">重置</el-button>
    </div>

    <el-empty v-if="!loading && list.length === 0" description="没有找到商品">
      <el-button type="primary" @click="$router.push('/publish')">发布一件闲置</el-button>
    </el-empty>
    <div v-else class="card-grid" v-loading="loading">
      <ProductCard v-for="p in list" :key="p.id" :product="p" />
    </div>

    <div class="pager" v-if="total > 0">
      <el-pagination
        layout="prev, pager, next, total"
        :total="total"
        :page-size="size"
        :current-page="page"
        @current-change="onPageChange"
      />
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import request from '../api/request'
import ProductCard from '../components/ProductCard.vue'

const route = useRoute()
const router = useRouter()
const filters = reactive({
  keyword: route.query.keyword || '',
  categoryId: route.query.categoryId ? Number(route.query.categoryId) : null,
  minPrice: route.query.minPrice ? Number(route.query.minPrice) : null,
  maxPrice: route.query.maxPrice ? Number(route.query.maxPrice) : null,
  campus: route.query.campus || '',
  sort: route.query.sort || ''
})
const list = ref([])
const categories = ref([])
const total = ref(0)
const page = ref(route.query.page ? Number(route.query.page) : 1)
const size = 12
const loading = ref(false)

function syncQuery() {
  router.replace({
    query: {
      keyword: filters.keyword || undefined,
      categoryId: filters.categoryId ?? undefined,
      minPrice: filters.minPrice ?? undefined,
      maxPrice: filters.maxPrice ?? undefined,
      campus: filters.campus || undefined,
      sort: filters.sort || undefined,
      page: page.value > 1 ? page.value : undefined
    }
  })
}

async function load() {
  loading.value = true
  try {
    const data = await request.get('/products', {
      params: {
        page: page.value,
        size,
        keyword: filters.keyword || undefined,
        categoryId: filters.categoryId || undefined,
        minPrice: filters.minPrice ?? undefined,
        maxPrice: filters.maxPrice ?? undefined,
        campus: filters.campus || undefined,
        sort: filters.sort || undefined
      }
    })
    list.value = data.records || []
    total.value = data.total || 0
  } finally {
    loading.value = false
  }
}

function search() {
  page.value = 1
  syncQuery()
  load()
}

function reset() {
  filters.keyword = ''
  filters.categoryId = null
  filters.minPrice = null
  filters.maxPrice = null
  filters.campus = ''
  filters.sort = ''
  search()
}

function onPageChange(p) {
  page.value = p
  syncQuery()
  load()
}

onMounted(async () => {
  categories.value = await request.get('/categories')
  load()
})
</script>
