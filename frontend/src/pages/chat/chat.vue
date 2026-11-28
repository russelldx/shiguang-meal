<script setup>
import { ref, computed, nextTick } from 'vue'
import { onLoad, onShow } from '@dcloudio/uni-app'
import { chatApi, settingApi } from '@/api'
import { pageBackground, isDark } from '@/theme'
import { getMealState } from '@/meal'
import FoodCard from '@/components/FoodCard.vue'

const CHAT_KEY = 'sg_chat_last'
const WELCOME_SUGGESTIONS = [
  '今天午饭吃什么',
  '最近花了多少钱',
  '我平时爱吃什么',
  '附近有什么好吃的'
]

const messages = ref([])
const input = ref('')
const sending = ref(false)
const conversationId = ref(null)
const activeConversation = ref(null)
const loadingConversation = ref(false)
const freshStart = ref(false)
const mealLabel = ref('')
const contextNote = ref('')
const scrollInto = ref('')
const scrollAnimated = ref(true)
const conversations = ref([])
const showHistory = ref(false)
const loadingHistory = ref(false)
let loadToken = 0
const bgStyle = computed(() => pageBackground())
const markSrc = computed(() => (isDark() ? '/static/shi-light.png' : '/static/shi-ink.png'))
const sessionHint = computed(() => {
  const active = activeConversation.value
  if (active && active.createdAt && dateKey(active.createdAt) !== dateKey(new Date())) {
    return `${conversationLabel(active)} ${timeText(active.updatedAt)}`
  }
  if (mealLabel.value) return `今天 · ${mealLabel.value}时段`
  return '今天 · 每天自动分对话'
})

function scrollToBottom(animate = true) {
  scrollAnimated.value = animate
  scrollInto.value = ''
  nextTick(() => {
    if (messages.value.length) {
      scrollInto.value = 'm' + (messages.value.length - 1)
    }
  })
}

function timeText(value) {
  if (!value) return ''
  return String(value).replace('T', ' ').slice(11, 16)
}

function toDate(value) {
  if (!value) return null
  const date = new Date(String(value).replace(' ', 'T'))
  return Number.isNaN(date.getTime()) ? null : date
}

function dateKey(value) {
  const date = value instanceof Date ? value : toDate(value)
  if (!date) return ''
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${date.getFullYear()}-${month}-${day}`
}

function yesterdayKey() {
  const date = new Date()
  date.setDate(date.getDate() - 1)
  return dateKey(date)
}

function conversationLabel(item) {
  const key = dateKey(item.createdAt)
  if (!key) return ''
  if (key === dateKey(new Date())) return '今天'
  if (key === yesterdayKey()) return '昨天'
  const date = toDate(item.createdAt)
  return `${date.getMonth() + 1}月${date.getDate()}日`
}

function pushAssistant(reply) {
  messages.value.push({
    role: 'assistant',
    content: reply.answer,
    foods: reply.foods || [],
    suggestions: reply.suggestions || [],
    routeName: reply.routeName || '',
    mealType: reply.mealType || null,
    time: ''
  })
}

async function send(text) {
  const content = (text || input.value).trim()
  if (!content || sending.value) return
  input.value = ''
  messages.value.push({ role: 'user', content, time: '' })
  scrollToBottom()
  sending.value = true
  try {
    const manual = getMealState()
    const reply = await chatApi.send({
      message: content,
      conversationId: conversationId.value,
      newSession: freshStart.value,
      mealType: manual ? Number(manual.value) : null
    })
    conversationId.value = reply.conversationId
    freshStart.value = false
    mealLabel.value = reply.mealLabel || ''
    if (reply.contextNote) contextNote.value = reply.contextNote
    uni.setStorageSync(CHAT_KEY, reply.conversationId)
    pushAssistant(reply)
    scrollToBottom()
  } catch (e) {
    // 请求层已经给出提示；保留用户消息便于重试
  } finally {
    sending.value = false
  }
}

function useSuggestion(text) {
  send(text)
}

function recordPick(card, mealTypeValue = null) {
  if (card && card.foodId) {
    const mt = Number(mealTypeValue)
    const suffix = mt >= 1 && mt <= 4 ? `&mealType=${mt}` : ''
    uni.navigateTo({ url: `/pages/edit/edit?foodId=${card.foodId}${suffix}` })
  } else {
    uni.navigateTo({ url: '/pages/edit/edit' })
  }
}

function newChat() {
  loadToken += 1
  conversationId.value = null
  activeConversation.value = null
  loadingConversation.value = false
  freshStart.value = true
  mealLabel.value = ''
  messages.value = []
  scrollInto.value = ''
  uni.removeStorageSync(CHAT_KEY)
  showHistory.value = false
}

async function loadConversation(id, item = null) {
  const token = ++loadToken
  conversationId.value = id
  activeConversation.value = item
    || conversations.value.find((conv) => String(conv.id) === String(id))
    || null
  freshStart.value = false
  mealLabel.value = ''
  uni.setStorageSync(CHAT_KEY, id)
  showHistory.value = false
  loadingConversation.value = true
  messages.value = []
  scrollInto.value = ''
  try {
    const list = await chatApi.messages(id)
    if (token !== loadToken) return
    messages.value = list.map((item) => ({
      role: item.role,
      content: item.content,
      foods: [],
      suggestions: [],
      routeName: '',
      time: timeText(item.createdAt)
    }))
    scrollToBottom(false)
  } catch (e) {
    if (token !== loadToken) return
    messages.value = []
  } finally {
    if (token === loadToken) loadingConversation.value = false
  }
}

async function openHistory() {
  showHistory.value = true
  loadingHistory.value = true
  try {
    conversations.value = await chatApi.conversations()
  } catch (e) {
    conversations.value = []
  } finally {
    loadingHistory.value = false
  }
}

/** 每次打开优先进入今天的会话；今天还没有就保持空白，由首条消息自动新建。 */
async function resumeToday() {
  try {
    const list = await chatApi.conversations()
    conversations.value = list
    const today = dateKey(new Date())
    const current = list.find((item) => dateKey(item.createdAt) === today)
    if (current) {
      await loadConversation(current.id, current)
      return
    }
    conversationId.value = null
    activeConversation.value = null
    freshStart.value = false
    messages.value = []
    uni.removeStorageSync(CHAT_KEY)
  } catch (e) {
    const last = uni.getStorageSync(CHAT_KEY)
    if (last) {
      await loadConversation(last)
    }
  }
}

function closeHistory() {
  showHistory.value = false
}

async function loadLimitNote() {
  try {
    const setting = await settingApi.get()
    const chars = Number(setting.chatContextLimit) || 400000
    const text = chars % 1000 === 0 ? chars / 1000 + 'k' : Math.round(chars / 100) / 10 + 'k'
    contextNote.value = `记忆上限 ${text}`
  } catch (e) {
    // 设置读取失败就不显示上限
  }
}

onLoad(async (query) => {
  if (query && query.conversationId) {
    await loadConversation(Number(query.conversationId))
    return
  }
  await resumeToday()
})

onShow(loadLimitNote)
</script>

<template>
  <view class="chat-screen" :style="bgStyle">
    <view class="chat-top">
      <view class="col">
        <text class="chat-title display">问问食光</text>
        <text class="muted">{{ sessionHint }} · {{ contextNote || '说心情、说预算、说想吃的' }}</text>
      </view>
      <view class="row top-actions">
        <text class="top-btn" @tap="openHistory">历史</text>
        <text class="top-btn" @tap="newChat">新对话</text>
      </view>
    </view>

    <view class="messages-wrap">
      <scroll-view
        scroll-y
        class="messages"
        :scroll-into-view="scrollInto"
        :scroll-with-animation="scrollAnimated"
      >
        <view v-if="loadingConversation" class="sheet-loading">正在打开这段对话…</view>
        <view v-else-if="!messages.length" class="welcome">
          <view class="welcome-badge">
            <image class="welcome-mark" :src="markSrc" mode="aspectFit" />
          </view>
          <text class="welcome-title">今天想吃点什么？</text>
          <text class="muted welcome-sub">我会结合你记过的饭、天气和预算来推荐；好好吃饭，也是认真生活。</text>
          <view class="welcome-chips">
            <view v-for="text in WELCOME_SUGGESTIONS" :key="text" class="chip soft" @tap="useSuggestion(text)">
              {{ text }}
            </view>
          </view>
        </view>

        <view
          v-for="(item, index) in messages"
          :id="'m' + index"
          :key="index"
          class="msg"
          :class="item.role === 'user' ? 'msg-user' : 'msg-assistant'"
        >
          <view v-if="item.role !== 'user'" class="bubble-avatar">
            <image class="avatar-mark" :src="markSrc" mode="aspectFit" />
          </view>
          <view class="bubble-wrap">
            <view class="bubble" :class="item.role === 'user' ? 'bubble-user' : 'bubble-assistant'">
              <text class="bubble-text">{{ item.content }}</text>
              <view v-if="item.routeName" class="route-tag">{{ item.routeName }}</view>
            </view>
            <view v-if="item.foods && item.foods.length" class="foods">
              <FoodCard
                v-for="(card, cardIndex) in item.foods"
                :key="cardIndex"
                :card="card"
                :index="cardIndex"
                @pick="recordPick(card, item.mealType)"
              />
            </view>
            <view v-if="item.suggestions && item.suggestions.length" class="suggestions">
              <text
                v-for="text in item.suggestions"
                :key="text"
                class="suggestion"
                @tap="useSuggestion(text)"
              >{{ text }}</text>
            </view>
            <text v-if="item.time" class="msg-time">{{ item.time }}</text>
          </view>
          <view v-if="item.role === 'user'" class="bubble-avatar user-avatar">我</view>
        </view>

        <view v-if="sending" class="msg msg-assistant">
          <view class="bubble-avatar">
            <image class="avatar-mark" :src="markSrc" mode="aspectFit" />
          </view>
          <view class="bubble bubble-assistant typing">
            <text class="dot" />
            <text class="dot" />
            <text class="dot" />
          </view>
        </view>
        <view class="scroll-pad" />
      </scroll-view>
    </view>

    <view class="composer">
      <input
        v-model="input"
        class="composer-input"
        placeholder="说说你的想法…"
        confirm-type="send"
        :disabled="sending"
        @confirm="send()"
      />
      <view class="send-btn" :class="{ disabled: sending || !input.trim() }" @tap="send()">发送</view>
    </view>

    <view v-if="showHistory" class="sheet-mask" @tap="closeHistory">
      <view class="sheet" :class="{ 'sheet-tall': conversations.length > 6 }" @tap.stop>
        <view class="sheet-head">
          <text class="sheet-title">近 30 天对话</text>
          <text class="sheet-close" @tap="closeHistory">关闭</text>
        </view>
        <scroll-view scroll-y class="conv-scroll">
          <view v-if="loadingHistory" class="sheet-loading">加载中…</view>
          <view v-else-if="conversations.length" class="conv-list">
            <view
              v-for="item in conversations"
              :key="item.id"
              class="conv-row"
              :class="{ active: String(item.id) === String(conversationId) }"
              @tap="loadConversation(item.id, item)"
            >
              <view class="col">
                <text class="conv-title">{{ item.title }}</text>
                <text class="muted">{{ conversationLabel(item) }} {{ timeText(item.updatedAt) }}</text>
              </view>
              <text class="arrow">›</text>
            </view>
          </view>
          <view v-else class="sheet-loading">还没有历史对话，今天聊过之后会出现在这里</view>
        </scroll-view>
      </view>
    </view>
  </view>
</template>

<style scoped>
.chat-screen {
  height: calc(100vh - var(--window-top, 0px) - var(--window-bottom, 0px));
  display: flex;
  flex-direction: column;
  background-color: var(--bg);
  background-size: cover;
  background-position: center;
}

.chat-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 18rpx 32rpx 16rpx;
  border-bottom: 1rpx solid var(--line);
}

.chat-title {
  font-size: 34rpx;
  font-weight: 600;
  letter-spacing: 1rpx;
}

.top-actions {
  gap: 24rpx;
}

.top-btn {
  font-size: 22rpx;
  color: var(--primary);
  padding: 2rpx 0;
  border-bottom: 1rpx solid var(--primary);
  letter-spacing: 1rpx;
}

.messages-wrap {
  flex: 1;
  min-height: 0;
  overflow: hidden;
}

.messages {
  height: 100%;
  padding: 0 28rpx;
}

.welcome {
  padding: 56rpx 20rpx 20rpx;
  display: flex;
  flex-direction: column;
  align-items: center;
  text-align: center;
}

.welcome-badge {
  width: 92rpx;
  height: 92rpx;
  border-radius: 2rpx;
  background: var(--primary-soft);
  border: 1rpx solid var(--primary);
  color: var(--primary);
  font-family: 'Songti SC', 'STSong', 'Noto Serif SC', serif;
  font-size: 46rpx;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
}

.welcome-mark {
  width: 60rpx;
  height: 60rpx;
}

.welcome-title {
  font-family: 'Songti SC', 'STSong', 'Noto Serif SC', serif;
  font-size: 36rpx;
  font-weight: 600;
  letter-spacing: 1rpx;
  margin-top: 26rpx;
}

.welcome-sub {
  margin-top: 12rpx;
  line-height: 1.6;
  max-width: 520rpx;
}

.welcome-chips {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  margin-top: 34rpx;
}

.msg {
  display: flex;
  align-items: flex-start;
  gap: 16rpx;
  margin: 22rpx 0;
}

.msg-user {
  justify-content: flex-end;
}

.bubble-avatar {
  width: 56rpx;
  height: 56rpx;
  border-radius: 2rpx;
  background: transparent;
  border: 1rpx solid var(--line);
  color: var(--primary);
  font-family: 'Songti SC', 'STSong', 'Noto Serif SC', serif;
  font-size: 25rpx;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.user-avatar {
  background: var(--primary);
  border-color: var(--primary);
  color: #fffdf9;
}

.avatar-mark {
  width: 36rpx;
  height: 36rpx;
}

.bubble-wrap {
  max-width: 78%;
  display: flex;
  flex-direction: column;
}

.msg-user .bubble-wrap {
  align-items: flex-end;
}

.bubble {
  padding: 18rpx 22rpx;
  border-radius: 2rpx;
  font-size: 27rpx;
  line-height: 1.75;
}

.bubble-assistant {
  background: var(--card);
  color: var(--text);
  border: 1rpx solid var(--line);
}

.bubble-user {
  background: var(--primary);
  color: #fffdf9;
}

.bubble-text {
  white-space: pre-wrap;
  word-break: break-word;
}

.route-tag {
  display: inline-block;
  margin-top: 10rpx;
  font-size: 18rpx;
  color: var(--primary);
  background: transparent;
  border: 1rpx solid var(--line);
  padding: 3rpx 10rpx;
  border-radius: 2rpx;
  letter-spacing: 1rpx;
}

.foods {
  margin-top: 12rpx;
  background: var(--card);
  border-radius: var(--radius);
  border: 1rpx solid var(--line);
  padding: 0 24rpx;
}

.suggestions {
  display: flex;
  flex-wrap: wrap;
  gap: 12rpx;
  margin-top: 14rpx;
}

.suggestion {
  font-size: 22rpx;
  color: var(--primary);
  background: transparent;
  border: 1rpx solid var(--line);
  padding: 8rpx 18rpx;
  border-radius: 2rpx;
}

.msg-time {
  font-size: 19rpx;
  color: var(--muted);
  margin-top: 8rpx;
}

.typing {
  display: flex;
  align-items: center;
  gap: 8rpx;
  padding: 24rpx 28rpx;
}

.dot {
  width: 12rpx;
  height: 12rpx;
  border-radius: 50%;
  background: var(--muted);
  animation: blink 1.2s infinite ease-in-out;
}

.dot:nth-child(2) {
  animation-delay: 0.2s;
}

.dot:nth-child(3) {
  animation-delay: 0.4s;
}

@keyframes blink {
  0%, 80%, 100% { opacity: 0.25; transform: translateY(0); }
  40% { opacity: 1; transform: translateY(-4rpx); }
}

.scroll-pad {
  height: 30rpx;
}

.composer {
  display: flex;
  align-items: center;
  gap: 16rpx;
  padding: 18rpx 28rpx calc(18rpx + env(safe-area-inset-bottom));
  background: var(--card-solid);
  border-top: 1rpx solid var(--line);
}

.composer-input {
  flex: 1;
  height: 80rpx;
  background: transparent;
  border: 1rpx solid var(--line);
  border-radius: 2rpx;
  padding: 16rpx 22rpx;
  font-size: 27rpx;
  line-height: 1.4;
  color: var(--text);
}

.send-btn {
  font-size: 24rpx;
  font-weight: 600;
  color: #fffdf9;
  background: var(--primary);
  padding: 20rpx 32rpx;
  border-radius: var(--radius);
  letter-spacing: 2rpx;
}

.send-btn.disabled {
  opacity: 0.4;
}

.sheet-mask {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: var(--window-bottom, 0px);
  background: rgba(24, 20, 16, 0.42);
  z-index: 60;
  display: flex;
  align-items: flex-end;
}

.sheet {
  width: 100%;
  max-height: 72vh;
  display: flex;
  flex-direction: column;
  overflow: hidden;
  background: var(--card-solid);
  border-radius: 0;
  border-top: 2rpx solid var(--text);
  padding: 34rpx 34rpx calc(34rpx + env(safe-area-inset-bottom));
  animation: sheetUp 0.28s ease;
}

.sheet-tall {
  height: 72vh;
}

.sheet-tall .conv-scroll {
  flex: 1;
  height: 0;
}

.conv-scroll {
  min-height: 0;
}

@keyframes sheetUp {
  from { transform: translateY(60rpx); opacity: 0.4; }
  to { transform: translateY(0); opacity: 1; }
}

.sheet-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 18rpx;
}

.sheet-title {
  font-size: 32rpx;
  font-weight: 600;
  letter-spacing: 1rpx;
}

.sheet-close {
  font-size: 25rpx;
  color: var(--muted);
  padding: 6rpx 10rpx;
}

.sheet-loading {
  padding: 50rpx 0;
  text-align: center;
  color: var(--muted);
  font-size: 25rpx;
}

.conv-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 22rpx 0;
  border-bottom: 1rpx solid var(--line);
}

.conv-row:last-child {
  border-bottom: none;
}

.conv-row.active .conv-title {
  color: var(--primary);
}

.conv-title {
  font-size: 27rpx;
  font-weight: 600;
  margin-bottom: 6rpx;
}

.arrow {
  color: var(--muted);
  font-size: 34rpx;
}
</style>
