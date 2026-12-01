<template>
  <div class="page">
    <h1 class="page-title">发布闲置</h1>
    <el-card shadow="never">
      <el-form :model="form" :rules="rules" ref="formRef" label-width="90px" class="form">
        <el-form-item label="商品图片">
          <el-upload
            list-type="picture-card"
            :http-request="upload"
            :on-remove="onRemove"
            :file-list="fileList"
            :limit="6"
            accept="image/jpeg,image/png,image/webp"
          >
            <el-icon><Plus /></el-icon>
          </el-upload>
          <div class="muted">最多 6 张，单张不超过 5MB</div>
        </el-form-item>

        <el-form-item label="智能分类" v-if="suggestions.length">
          <span class="muted">根据首张图片推荐：</span>
          <el-tag
            v-for="s in suggestions"
            :key="s.category"
            class="suggest"
            :effect="chosenCategory === s.category ? 'dark' : 'plain'"
            @click="chooseSuggestion(s)"
          >
            {{ s.category }} {{ (s.confidence * 100).toFixed(0) }}%
          </el-tag>
        </el-form-item>

        <el-form-item label="标题" prop="title">
          <el-input v-model="form.title" maxlength="100" show-word-limit placeholder="例如：九成新台灯，宿舍自提" />
        </el-form-item>

        <el-form-item label="分类" prop="categoryId">
          <el-select v-model="form.categoryId" placeholder="请选择分类" style="width: 240px">
            <el-option v-for="c in categories" :key="c.id" :label="c.name" :value="c.id" />
          </el-select>
        </el-form-item>

        <el-form-item label="价格" prop="price">
          <el-input-number v-model="form.price" :min="0.01" :precision="2" :step="1" />
          <span class="muted" style="margin-left: 16px">原价</span>
          <el-input-number v-model="form.originalPrice" :min="0" :precision="2" :step="1" style="margin-left: 8px" />
        </el-form-item>

        <el-form-item label="成色">
          <el-select v-model="form.conditionLevel" placeholder="请选择" style="width: 240px">
            <el-option label="全新" :value="1" />
            <el-option label="九成新" :value="2" />
            <el-option label="八成新" :value="3" />
            <el-option label="六成新" :value="4" />
            <el-option label="有使用痕迹" :value="5" />
          </el-select>
        </el-form-item>

        <el-form-item label="校区">
          <el-input v-model="form.campus" placeholder="例如 龙泉校区" style="width: 240px" />
        </el-form-item>

        <el-form-item label="交易地点">
          <el-input v-model="form.tradeLocation" placeholder="例如 三栋宿舍楼下" style="width: 320px" />
        </el-form-item>

        <el-form-item label="描述">
          <el-input v-model="form.description" type="textarea" :rows="4" maxlength="1000" show-word-limit
                    placeholder="说明使用情况、配件、可议价空间等" />
        </el-form-item>

        <el-form-item>
          <el-button type="primary" :loading="submitting" @click="submit">发布</el-button>
          <el-button @click="router.back()">取消</el-button>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import request from '../api/request'

const router = useRouter()
const formRef = ref()
const categories = ref([])
const fileList = ref([])
const images = ref([])
const suggestions = ref([])
const chosenCategory = ref('')
const submitting = ref(false)

const form = reactive({
  title: '',
  description: '',
  price: 1,
  originalPrice: null,
  categoryId: null,
  conditionLevel: 2,
  campus: '',
  tradeLocation: '',
  stock: 1
})

const rules = {
  title: [{ required: true, message: '请填写标题', trigger: 'blur' }],
  price: [{ required: true, message: '请填写价格', trigger: 'blur' }],
  categoryId: [{ required: true, message: '请选择分类', trigger: 'change' }]
}

async function upload(options) {
  const data = new FormData()
  data.append('file', options.file)
  try {
    const res = await request.post('/upload', data, { headers: { 'Content-Type': 'multipart/form-data' } })
    images.value.push(res.url)
    options.onSuccess(res)
    if (images.value.length === 1) {
      await recognize(res.url)
    }
  } catch (e) {
    ElMessage.error('图片上传失败，请重试')
    options.onError(e)
  }
}

async function recognize(url) {
  try {
    const res = await request.post(`/recognize?imageUrl=${encodeURIComponent(url)}`)
    suggestions.value = res || []
  } catch (e) {
    suggestions.value = []
  }
}

function chooseSuggestion(s) {
  const matched = categories.value.find((c) => c.name === s.category)
  if (matched) {
    form.categoryId = matched.id
    chosenCategory.value = s.category
  } else {
    chosenCategory.value = s.category
  }
}

function onRemove(file) {
  const url = file.response?.url || file.url
  images.value = images.value.filter((u) => u !== url)
}

async function submit() {
  await formRef.value.validate()
  submitting.value = true
  try {
    const id = await request.post('/products', { ...form, images: images.value })
    ElMessage.success('发布成功')
    router.push(`/products/${id}`)
  } finally {
    submitting.value = false
  }
}

onMounted(async () => {
  categories.value = await request.get('/categories')
})
</script>

<style scoped>
.form {
  max-width: 760px;
}
.suggest {
  margin-right: 8px;
  cursor: pointer;
}
</style>
