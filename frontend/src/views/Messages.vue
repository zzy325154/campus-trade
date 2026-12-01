<template>
  <div class="page messages">
    <el-card shadow="never" class="sidebar">
      <div class="sidebar-title">会话</div>
      <el-empty v-if="conversations.length === 0" description="暂无会话" :image-size="60" />
      <div
        v-for="c in conversations"
        :key="c.conversationId"
        class="conv"
        :class="{ active: c.conversationId === activeId }"
        @click="openConversation(c.conversationId)"
      >
        <div class="conv-id">{{ names[c.otherId] || ('用户 ' + c.otherId) }}</div>
        <div class="muted">{{ c.messageCount }} 条 · {{ c.lastTime }}</div>
      </div>
    </el-card>

    <el-card shadow="never" class="chat">
      <template v-if="activeId">
        <div class="chat-header">
          <span>与 {{ names[Number(otherName)] || otherName }} 的对话</span>
          <el-button size="small" text type="danger" @click="reportVisible = true">举报该用户</el-button>
        </div>
        <div class="chat-body" ref="bodyRef">
          <div v-for="m in messages" :key="m.id" class="msg" :class="{ mine: m.fromUserId === myId }">
            <div class="bubble">{{ m.content }}</div>
            <div class="time">{{ m.createdAt }}</div>
          </div>
          <el-empty v-if="messages.length === 0" description="还没有消息，打个招呼吧" :image-size="60" />
        </div>
        <div class="chat-input">
          <el-input v-model="draft" placeholder="输入消息，回车发送" @keyup.enter="send" />
          <el-button type="primary" :loading="sending" @click="send">发送</el-button>
        </div>
      </template>
      <el-empty v-else description="从左侧选择会话，或从商品页联系卖家" />
    </el-card>

    <el-dialog v-model="reportVisible" title="举报用户" width="420px">
      <el-input v-model="reportReason" type="textarea" :rows="3" placeholder="请说明举报理由" />
      <template #footer>
        <el-button @click="reportVisible = false">取消</el-button>
        <el-button type="primary" @click="submitReport">提交</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, onUnmounted, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import request from '../api/request'
import { useUserStore } from '../stores/user'

const route = useRoute()
const store = useUserStore()
const conversations = ref([])
const names = ref({})
const messages = ref([])
const activeId = ref('')
const draft = ref('')
const sending = ref(false)
const reportVisible = ref(false)
const reportReason = ref('')
const bodyRef = ref()
const myId = computed(() => store.profile?.userId)

const otherName = computed(() => {
  if (!activeId.value) return ''
  const parts = activeId.value.split(':').map(Number)
  return String(parts.find((id) => id !== myId.value) ?? '')
})

function convIdOf(a, b) {
  return a < b ? `${a}:${b}` : `${b}:${a}`
}

async function loadConversations() {
  const raw = await request.get('/conversations')
  conversations.value = raw.map((c) => {
    const [a, b] = c.conversationId.split(':').map(Number)
    return { ...c, otherId: a === myId.value ? b : a }
  })
  const ids = [...new Set(conversations.value.map((c) => c.otherId))]
  const entries = await Promise.all(
    ids.map(async (id) => {
      try {
        const brief = await request.get(`/users/${id}/brief`)
        return [id, brief.nickname]
      } catch (e) {
        return [id, '用户 ' + id]
      }
    })
  )
  names.value = Object.fromEntries(entries)
}

async function openConversation(id) {
  activeId.value = id
  messages.value = await fetchMessages()
  await nextTick()
  if (bodyRef.value) bodyRef.value.scrollTop = bodyRef.value.scrollHeight
}

async function fetchMessages() {
  const data = await request.get(`/conversations/${encodeURIComponent(activeId.value)}/messages`, {
    params: { page: 1, size: 50 }
  })
  return (data.records || []).slice().reverse()
}

function atBottom() {
  const el = bodyRef.value
  return !el || el.scrollTop + el.clientHeight >= el.scrollHeight - 40
}

async function refreshMessages() {
  if (!activeId.value) return
  const stick = atBottom()
  const records = await fetchMessages()
  const oldLast = messages.value[messages.value.length - 1]?.id
  const newLast = records[records.length - 1]?.id
  if (oldLast === newLast) return
  messages.value = records
  if (stick) {
    await nextTick()
    if (bodyRef.value) bodyRef.value.scrollTop = bodyRef.value.scrollHeight
  }
}

async function send() {
  const content = draft.value.trim()
  if (!content) return
  const to = Number(otherName.value)
  if (!to) {
    ElMessage.warning('会话对象无效')
    return
  }
  sending.value = true
  try {
    await request.post('/messages', { toUserId: to, content })
    draft.value = ''
    await openConversation(activeId.value)
    await loadConversations()
  } finally {
    sending.value = false
  }
}

async function submitReport() {
  const reason = reportReason.value.trim()
  if (!reason) {
    ElMessage.warning('请填写举报理由')
    return
  }
  await request.post('/reports', { targetType: 2, targetId: Number(otherName.value), reason })
  ElMessage.success('举报已提交')
  reportVisible.value = false
  reportReason.value = ''
}

let pollTimer = null

onMounted(async () => {
  await loadConversations()
  const to = Number(route.query.to)
  if (to) {
    try {
      const brief = await request.get(`/users/${to}/brief`)
      names.value = { ...names.value, [to]: brief.nickname }
    } catch (e) {
      /* 忽略，头部回退为 id */
    }
    activeId.value = convIdOf(myId.value, to)
    await openConversation(activeId.value)
  }
  pollTimer = setInterval(() => {
    refreshMessages().catch(() => {})
  }, 5000)
})

onUnmounted(() => {
  if (pollTimer) clearInterval(pollTimer)
})
</script>

<style scoped>
.messages {
  display: grid;
  grid-template-columns: 260px 1fr;
  gap: 16px;
  height: calc(100vh - 120px);
}
.sidebar {
  overflow-y: auto;
}
.sidebar-title {
  font-weight: 600;
  margin-bottom: 12px;
}
.conv {
  padding: 10px;
  border-radius: 6px;
  cursor: pointer;
  margin-bottom: 6px;
}
.conv:hover {
  background: #f5f7fa;
}
.conv.active {
  background: #ecf5ff;
}
.conv-id {
  font-size: 14px;
  margin-bottom: 4px;
}
.chat {
  display: flex;
  flex-direction: column;
  height: 100%;
}
.chat-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  font-weight: 600;
  padding-bottom: 12px;
  border-bottom: 1px solid #ebeef5;
}
.chat-body {
  flex: 1;
  overflow-y: auto;
  padding: 16px 4px;
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.msg {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
}
.msg.mine {
  align-items: flex-end;
}
.bubble {
  max-width: 70%;
  padding: 8px 12px;
  border-radius: 8px;
  background: #f4f4f5;
  line-height: 1.5;
  word-break: break-all;
}
.msg.mine .bubble {
  background: #409eff;
  color: #fff;
}
.time {
  font-size: 11px;
  color: #c0c4cc;
  margin-top: 4px;
}
.chat-input {
  display: flex;
  gap: 8px;
  padding-top: 12px;
  border-top: 1px solid #ebeef5;
}
@media (max-width: 800px) {
  .messages {
    grid-template-columns: 1fr;
    height: auto;
  }
  .sidebar {
    max-height: 200px;
  }
  .chat {
    min-height: 60vh;
  }
}
</style>
