<script setup lang="ts">
import { nextTick, onBeforeUnmount, onMounted, ref, watch } from 'vue'

import {
  deleteAigcSession,
  fetchAigcSessionMessages,
  fetchAigcSessions,
  fetchHotQuestions,
  streamAigcChat,
  type AigcProductCard,
  type AigcSession,
  type AigcStreamEvent,
} from '@/api/aigc'
import { useUserStore } from '@/stores/user'
import { assistantOpen, closeAssistant, openAssistant, toggleAssistant } from './assistantState'

interface ChatMessage {
  id: number
  role: 'user' | 'assistant'
  content: string
  products?: AigcProductCard[]
  error?: boolean
}

const STORAGE_KEY = 'fkmall_aigc_conversation_id'

const user = useUserStore()

const DEFAULT_HOT_QUESTIONS = [
  '帮我推荐一款适合送长辈的礼物',
  '有什么性价比高的手机推荐？',
  '最近有什么优惠活动？',
  '怎么申请退换货？',
]

let messageSeq = 0

function nextId() {
  messageSeq += 1
  return messageSeq
}

function readConversationId(): string {
  try {
    return localStorage.getItem(STORAGE_KEY) ?? ''
  } catch {
    return ''
  }
}

function createWelcome(): ChatMessage {
  return {
    id: nextId(),
    role: 'assistant',
    content:
      '你好，我是方块商城的 AI 导购客服～ 可以帮你找商品、比较价格、了解优惠和售后规则。想买点什么？',
  }
}

const conversationId = ref(readConversationId())
const messages = ref<ChatMessage[]>([createWelcome()])
const input = ref('')
const streaming = ref(false)
const hotQuestions = ref<string[]>(DEFAULT_HOT_QUESTIONS)
const listRef = ref<HTMLElement | null>(null)
const inputRef = ref<HTMLTextAreaElement | null>(null)

let abortController: AbortController | null = null

function setConversationId(id: string) {
  conversationId.value = id
  try {
    if (id) localStorage.setItem(STORAGE_KEY, id)
    else localStorage.removeItem(STORAGE_KEY)
  } catch {
    // localStorage 不可用时忽略，仅当前页面内保持会话
  }
}

function formatPrice(value: number | string | null | undefined) {
  const price = Number(value ?? 0)
  return Number.isFinite(price) ? price.toFixed(2) : '0.00'
}

function scrollToBottom() {
  void nextTick(() => {
    if (listRef.value) listRef.value.scrollTop = listRef.value.scrollHeight
  })
}

function handleEvent(assistantIndex: number, event: AigcStreamEvent) {
  const current = messages.value[assistantIndex]
  if (!current) return

  if (event.type === 'delta') {
    if (event.content) current.content += event.content
  } else if (event.type === 'cards') {
    current.products = event.products ?? []
    if (event.conversationId) setConversationId(event.conversationId)
  } else if (event.type === 'done') {
    if (event.conversationId) setConversationId(event.conversationId)
  } else if (event.type === 'error') {
    current.error = true
    current.content = event.content || 'AI 导购暂时开小差了，请稍后再试'
    if (event.conversationId) setConversationId(event.conversationId)
  }
}

async function send(text?: string) {
  const question = (text ?? input.value).trim()
  if (!question || streaming.value) return

  input.value = ''
  streaming.value = true

  messages.value.push({
    id: nextId(),
    role: 'user',
    content: question,
  })
  messages.value.push({
    id: nextId(),
    role: 'assistant',
    content: '',
  })
  const assistantIndex = messages.value.length - 1

  const controller = new AbortController()
  abortController = controller
  let finished = false

  try {
    await streamAigcChat({
      message: question,
      conversationId: conversationId.value || undefined,
      signal: controller.signal,
      onEvent: (event) => {
        if (event.type === 'done' || event.type === 'error') finished = true
        handleEvent(assistantIndex, event)
      },
    })

    const current = messages.value[assistantIndex]
    if (current && !finished && !current.content && !current.error) {
      current.content = '抱歉，这次没有生成内容，请再试一次。'
    }
  } catch (error) {
    const current = messages.value[assistantIndex]
    if (current) {
      if ((error as Error)?.name === 'AbortError') {
        if (!current.content) current.content = '已停止生成。'
      } else {
        current.error = true
        current.content = (error as Error)?.message || 'AI 服务暂时不可用，请稍后再试'
      }
    }
  } finally {
    streaming.value = false
    abortController = null
    void nextTick(() => inputRef.value?.focus())
  }
}

function stop() {
  abortController?.abort()
}

/** 回车发送；Shift+Enter 换行；中文输入法组合输入期间不触发 */
function onInputKeydown(event: KeyboardEvent) {
  if (event.key !== 'Enter' || event.shiftKey || event.isComposing) return
  event.preventDefault()
  void send()
}

function newConversation() {
  abortController?.abort()
  setConversationId('')
  messages.value = [createWelcome()]
  input.value = ''
}

/* ======================= 登录用户的历史会话 ======================= */

const historyOpen = ref(false)
const sessions = ref<AigcSession[]>([])
const sessionsLoading = ref(false)
const historyError = ref('')

function formatTime(value: number | undefined) {
  if (!value) return ''
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return ''
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  const hour = String(date.getHours()).padStart(2, '0')
  const minute = String(date.getMinutes()).padStart(2, '0')
  return `${month}-${day} ${hour}:${minute}`
}

async function loadSessions() {
  if (!user.isLogin) return
  sessionsLoading.value = true
  historyError.value = ''
  try {
    sessions.value = await fetchAigcSessions()
  } catch (error) {
    historyError.value = (error as Error)?.message || '加载历史会话失败'
  } finally {
    sessionsLoading.value = false
  }
}

function toggleHistory() {
  if (!user.isLogin) return
  historyOpen.value = !historyOpen.value
  if (historyOpen.value) void loadSessions()
}

async function openSession(session: AigcSession) {
  if (streaming.value) stop()
  historyError.value = ''
  try {
    const records = await fetchAigcSessionMessages(session.conversationId)
    setConversationId(session.conversationId)
    messages.value = records.map((record) => ({
      id: nextId(),
      role: record.role,
      content: record.content,
      products: record.products ?? undefined,
    }))
    if (!messages.value.length) messages.value = [createWelcome()]
    historyOpen.value = false
    scrollToBottom()
  } catch (error) {
    historyError.value = (error as Error)?.message || '加载会话消息失败'
  }
}

async function removeSession(session: AigcSession) {
  if (!window.confirm(`删除会话「${session.title}」？`)) return
  try {
    await deleteAigcSession(session.conversationId)
    sessions.value = sessions.value.filter((item) => item.conversationId !== session.conversationId)
    if (conversationId.value === session.conversationId) {
      setConversationId('')
      messages.value = [createWelcome()]
    }
  } catch (error) {
    historyError.value = (error as Error)?.message || '删除会话失败'
  }
}

onMounted(async () => {
  const remote = await fetchHotQuestions()
  if (remote.length) hotQuestions.value = remote
})

onBeforeUnmount(() => {
  abortController?.abort()
})

watch(messages, scrollToBottom, { deep: true })

watch(assistantOpen, (open) => {
  if (!open) return
  scrollToBottom()
  void nextTick(() => inputRef.value?.focus())
})

// 退出登录后清空当前对话，避免下一个使用浏览器的人看到上一位用户的聊天内容
watch(
  () => user.isLogin,
  (isLogin, wasLogin) => {
    if (wasLogin && !isLogin) {
      historyOpen.value = false
      sessions.value = []
      newConversation()
    }
  },
)
</script>

<template>
  <div class="aigc">
    <button
      v-show="!assistantOpen"
      type="button"
      class="aigc__launcher"
      title="打开 AI 导购客服"
      @click="openAssistant()"
    >
      <span class="aigc__launcher-icon">AI</span>
      <span>客服</span>
    </button>

    <section
      v-if="assistantOpen"
      class="panel"
      role="dialog"
      aria-modal="false"
      aria-label="方块商城 AI 导购客服"
      @keydown.esc="closeAssistant()"
    >
      <header class="panel__header">
        <div class="panel__identity">
          <span class="panel__avatar">AI</span>
          <div>
            <strong class="panel__title">方块 AI 导购客服</strong>
            <p class="panel__subtitle">商品推荐 · 优惠咨询 · 售后答疑</p>
          </div>
        </div>
        <div class="panel__actions">
          <button
            v-if="user.isLogin"
            type="button"
            class="panel__icon-btn"
            :title="historyOpen ? '返回当前对话' : '历史会话'"
            @click="toggleHistory()"
          >
            {{ historyOpen ? '对话' : '历史' }}
          </button>
          <button type="button" class="panel__icon-btn" title="开始新会话" @click="newConversation()">
            新会话
          </button>
          <button type="button" class="panel__icon-btn panel__icon-btn--close" title="关闭" @click="toggleAssistant()">
            ×
          </button>
        </div>
      </header>

      <div ref="listRef" class="panel__messages" aria-live="polite">
        <template v-if="historyOpen">
          <div class="history">
            <div class="history__head">
              <p class="history__title">历史会话</p>
              <button type="button" class="history__link" @click="loadSessions()">刷新</button>
            </div>
            <p v-if="sessionsLoading" class="history__hint">加载中…</p>
            <p v-else-if="historyError" class="history__hint history__hint--error">{{ historyError }}</p>
            <p v-else-if="!sessions.length" class="history__hint">
              还没有历史会话，登录后发送第一条消息会自动记录。
            </p>
            <ul v-else class="history__list">
              <li v-for="session in sessions" :key="session.conversationId" class="history__item">
                <button type="button" class="history__open" @click="openSession(session)">
                  <span class="history__name">{{ session.title }}</span>
                  <span class="history__time">{{ formatTime(session.updatedAt) }}</span>
                </button>
                <button
                  type="button"
                  class="history__delete"
                  title="删除会话"
                  @click="removeSession(session)"
                >
                  删
                </button>
              </li>
            </ul>
          </div>
        </template>

        <template v-else>
        <div
          v-for="message in messages"
          :key="message.id"
          class="msg"
          :class="`msg--${message.role}`"
        >
          <div class="msg__bubble" :class="{ 'msg__bubble--error': message.error }">
            <p v-if="message.content" class="msg__text">{{ message.content }}</p>
            <p v-else-if="message.role === 'assistant'" class="msg__thinking">正在思考…</p>

            <ul v-if="message.products?.length" class="cards">
              <li v-for="product in message.products" :key="product.skuId" class="card">
                <RouterLink :to="`/item/${product.skuId}`" class="card__link" @click="closeAssistant()">
                  <img
                    v-if="product.image"
                    :src="product.image"
                    :alt="product.title"
                    class="card__img"
                    loading="lazy"
                  />
                  <div class="card__info">
                    <p class="card__title">{{ product.title }}</p>
                    <p class="card__price">¥{{ formatPrice(product.price) }}</p>
                    <p class="card__meta">
                      <span v-if="product.brandName">{{ product.brandName }}</span>
                      <span v-if="product.hasStock === false" class="card__soldout">无货</span>
                    </p>
                  </div>
                </RouterLink>
              </li>
            </ul>
          </div>
        </div>

        <div v-if="!streaming && messages.length <= 1" class="hot">
          <p class="hot__title">你可以这样问</p>
          <button
            v-for="question in hotQuestions"
            :key="question"
            type="button"
            class="hot__item"
            @click="send(question)"
          >
            {{ question }}
          </button>
        </div>
        </template>
      </div>

      <footer class="panel__footer">
        <div class="panel__input-row">
          <textarea
            ref="inputRef"
            v-model="input"
            class="panel__input"
            rows="1"
            maxlength="4000"
            placeholder="想找什么商品？或问优惠、售后问题…"
            @keydown="onInputKeydown"
          />
          <button
            v-if="streaming"
            type="button"
            class="panel__btn panel__btn--stop"
            @click="stop()"
          >
            停止
          </button>
          <button
            v-else
            type="button"
            class="panel__btn"
            :disabled="!input.trim()"
            @click="send()"
          >
            发送
          </button>
        </div>
        <p class="panel__tip">
          AI 生成内容仅供参考，商品价格与库存以详情页为准<span v-if="!user.isLogin">；登录后可保存会话记录</span>
        </p>
      </footer>
    </section>
  </div>
</template>

<style scoped>
.aigc__launcher {
  position: fixed;
  right: 20px;
  bottom: 16px;
  z-index: 210;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 2px;
  width: 56px;
  height: 56px;
  border-radius: 50%;
  background: linear-gradient(135deg, var(--brand), var(--brand-dark));
  color: #fff;
  font-size: 11px;
  box-shadow: var(--shadow-md);
  transition: transform 0.2s, box-shadow 0.2s;
}

.aigc__launcher:hover {
  transform: translateY(-2px);
  box-shadow: 0 12px 30px rgba(225, 37, 27, 0.32);
}

.aigc__launcher-icon {
  font-size: 13px;
  font-weight: 700;
  letter-spacing: 0.5px;
  line-height: 1;
}

.panel {
  position: fixed;
  right: 84px;
  bottom: 24px;
  z-index: 1000;
  display: flex;
  flex-direction: column;
  width: 380px;
  max-width: calc(100vw - 32px);
  height: min(620px, calc(100vh - 48px));
  overflow: hidden;
  border: 1px solid var(--line);
  border-radius: var(--radius-lg);
  background: var(--white);
  box-shadow: 0 16px 48px rgba(31, 35, 41, 0.18);
}

.panel__header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 14px;
  border-bottom: 1px solid var(--line);
  background: var(--white);
}

.panel__identity {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 0;
}

.panel__avatar {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 auto;
  width: 34px;
  height: 34px;
  border-radius: 50%;
  background: linear-gradient(135deg, var(--brand), var(--brand-dark));
  color: #fff;
  font-size: 12px;
  font-weight: 700;
}

.panel__title {
  display: block;
  font-size: 14px;
  color: var(--text);
  white-space: nowrap;
}

.panel__subtitle {
  margin-top: 1px;
  font-size: 11px;
  color: var(--text-3);
  white-space: nowrap;
}

.panel__actions {
  display: flex;
  align-items: center;
  gap: 6px;
  flex: 0 0 auto;
}

.panel__icon-btn {
  padding: 4px 6px;
  border-radius: var(--radius-sm);
  color: var(--text-2);
  font-size: 12px;
  line-height: 1.4;
  white-space: nowrap;
}

.panel__icon-btn:hover {
  background: var(--bg-soft);
  color: var(--brand);
}

.panel__icon-btn--close {
  font-size: 20px;
  line-height: 1;
  padding: 2px 6px;
}

.panel__messages {
  flex: 1;
  overflow-y: auto;
  padding: 14px 12px;
  background: var(--bg-soft);
}

.msg {
  display: flex;
  margin-bottom: 12px;
}

.msg--user {
  justify-content: flex-end;
}

.msg__bubble {
  max-width: 88%;
  padding: 9px 12px;
  border: 1px solid var(--line);
  border-radius: 12px;
  background: var(--white);
  color: var(--text);
  font-size: 13px;
  line-height: 1.65;
  word-break: break-word;
}

.msg--user .msg__bubble {
  border-color: var(--brand);
  border-top-right-radius: 4px;
  background: var(--brand);
  color: #fff;
}

.msg--assistant .msg__bubble {
  border-top-left-radius: 4px;
}

.msg__bubble--error {
  border-color: #ffd4d1;
  background: var(--brand-tint);
  color: var(--brand-dark);
}

.msg__text {
  white-space: pre-wrap;
}

.msg__thinking {
  color: var(--text-3);
}

.cards {
  display: flex;
  flex-direction: column;
  gap: 8px;
  margin-top: 10px;
}

.card {
  border: 1px solid var(--line);
  border-radius: var(--radius);
  background: var(--white);
  overflow: hidden;
  transition: box-shadow 0.2s, border-color 0.2s;
}

.card:hover {
  border-color: #ffd4d1;
  box-shadow: var(--shadow-sm);
}

.card__link {
  display: flex;
  gap: 10px;
  padding: 8px;
  color: inherit;
}

.card__img {
  flex: 0 0 auto;
  width: 56px;
  height: 56px;
  object-fit: contain;
  border-radius: var(--radius-sm);
  background: var(--bg-soft);
}

.card__info {
  min-width: 0;
  flex: 1;
}

.card__title {
  display: -webkit-box;
  overflow: hidden;
  color: var(--text);
  font-size: 12px;
  line-height: 1.45;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}

.card__price {
  margin-top: 4px;
  color: var(--brand);
  font-size: 14px;
  font-weight: 700;
}

.card__meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 6px;
  margin-top: 3px;
  color: var(--text-3);
  font-size: 11px;
}

.card__soldout {
  color: var(--text-3);
}

.hot {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 4px;
}

.hot__title {
  width: 100%;
  color: var(--text-3);
  font-size: 12px;
}

.hot__item {
  padding: 6px 10px;
  border: 1px solid var(--line-strong);
  border-radius: 16px;
  background: var(--white);
  color: var(--text-2);
  font-size: 12px;
  line-height: 1.4;
  text-align: left;
  transition: border-color 0.2s, color 0.2s, background 0.2s;
}

.hot__item:hover {
  border-color: var(--brand);
  background: var(--brand-tint);
  color: var(--brand);
}

.panel__footer {
  padding: 10px 12px 8px;
  border-top: 1px solid var(--line);
  background: var(--white);
}

.panel__input-row {
  display: flex;
  align-items: flex-end;
  gap: 8px;
}

.panel__input {
  flex: 1;
  min-width: 0;
  max-height: 96px;
  padding: 8px 10px;
  border: 1px solid var(--line-strong);
  border-radius: var(--radius);
  background: var(--white);
  color: var(--text);
  font-size: 13px;
  line-height: 1.5;
  resize: none;
  outline: none;
}

.panel__input:focus {
  border-color: var(--brand);
  box-shadow: 0 0 0 2px rgba(225, 37, 27, 0.1);
}

.panel__btn {
  flex: 0 0 auto;
  height: 36px;
  padding: 0 14px;
  border-radius: var(--radius);
  background: var(--brand);
  color: #fff;
  font-size: 13px;
  transition: background 0.2s, opacity 0.2s;
}

.panel__btn:hover:not(:disabled) {
  background: var(--brand-dark);
}

.panel__btn:disabled {
  cursor: not-allowed;
  opacity: 0.45;
}

.panel__btn--stop {
  background: var(--text-2);
}

.panel__btn--stop:hover {
  background: var(--text);
}

.panel__tip {
  margin-top: 6px;
  color: var(--text-3);
  font-size: 11px;
  text-align: center;
}

.history {
  padding: 2px 2px 8px;
}

.history__head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 10px;
}

.history__title {
  color: var(--text);
  font-size: 13px;
  font-weight: 600;
}

.history__link {
  color: var(--brand);
  font-size: 12px;
}

.history__hint {
  padding: 18px 8px;
  color: var(--text-3);
  font-size: 12px;
  line-height: 1.7;
  text-align: center;
}

.history__hint--error {
  color: var(--brand-dark);
}

.history__list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.history__item {
  display: flex;
  align-items: stretch;
  gap: 6px;
}

.history__open {
  display: flex;
  flex: 1;
  flex-direction: column;
  align-items: flex-start;
  gap: 4px;
  min-width: 0;
  padding: 9px 10px;
  border: 1px solid var(--line);
  border-radius: var(--radius);
  background: var(--white);
  text-align: left;
  transition: border-color 0.2s, box-shadow 0.2s;
}

.history__open:hover {
  border-color: #ffd4d1;
  box-shadow: var(--shadow-sm);
}

.history__name {
  display: -webkit-box;
  overflow: hidden;
  color: var(--text);
  font-size: 12px;
  line-height: 1.5;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}

.history__time {
  color: var(--text-3);
  font-size: 11px;
}

.history__delete {
  flex: 0 0 auto;
  padding: 0 8px;
  border: 1px solid transparent;
  border-radius: var(--radius);
  color: var(--text-3);
  font-size: 12px;
  transition: color 0.2s, background 0.2s;
}

.history__delete:hover {
  background: var(--brand-tint);
  color: var(--brand);
}

@media (max-width: 560px) {
  .panel {
    right: 12px;
    left: 12px;
    bottom: 84px;
    width: auto;
    height: min(72vh, 560px);
  }
}
</style>
