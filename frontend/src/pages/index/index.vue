<script setup>
import { ref, computed } from 'vue'
import { onShow, onPullDownRefresh } from '@dcloudio/uni-app'
import { homeApi, recommendApi } from '@/api'
import { getUser } from '@/api/request'
import { pageBackground } from '@/theme'
import {
  MEAL_TYPES,
  currentMealType,
  getMealState,
  setMealType,
  clearMealType,
  mealLabel as mealName,
  mealNote
} from '@/meal'
import FoodCard from '@/components/FoodCard.vue'

const loading = ref(true)
const home = ref(null)
const rank = ref([])
const shuffling = ref(false)
const bgStyle = computed(() => pageBackground())
const user = ref(getUser() || {})
const MEAL_OPTIONS = [{ value: 0, label: '自动（按时间）' }, ...MEAL_TYPES]
const MEAL_LABELS = MEAL_OPTIONS.map((item) => item.label)
const mealType = ref(currentMealType())
const mealNoteText = ref(mealNote())
const manualMeal = ref(mealValue())

function mealValue() {
  const state = getMealState()
  return state ? Number(state.value) : null
}

const mealIndex = computed(() => {
  if (!manualMeal.value) return 0
  const index = MEAL_OPTIONS.findIndex((item) => item.value === Number(manualMeal.value))
  return index > 0 ? index : 0
})

function refreshMeal() {
  mealType.value = currentMealType()
  mealNoteText.value = mealNote()
  manualMeal.value = mealValue()
}

const nickname = computed(() => (home.value && user.value.nickname) || '人间值得')
const initial = computed(() => (nickname.value || '食').slice(0, 1))
const budgetPercent = computed(() => {
  if (!home.value || !home.value.weeklyBudget) return 0
  return Math.min(100, Math.round((home.value.weekSpending / home.value.weeklyBudget) * 100))
})
const mealLabel = computed(() => {
  const value = (home.value && home.value.mealType) || currentMealType()
  return mealName(value) || '这一餐'
})

async function load() {
  refreshMeal()
  try {
    home.value = await homeApi.home(currentMealType())
    user.value = getUser() || user.value
    try {
      rank.value = await homeApi.rank(3)
    } catch (e) {
      rank.value = []
    }
  } finally {
    loading.value = false
  }
}

function onMealChange(e) {
  const option = MEAL_OPTIONS[Number(e.detail.value)]
  if (!option || option.value === 0) {
    clearMealType()
  } else {
    setMealType(option.value)
  }
  load()
}

async function shuffle() {
  if (shuffling.value) return
  shuffling.value = true
  try {
    const result = await recommendApi.random(currentMealType())
    if (home.value) {
      home.value.todayPick = result
    }
  } finally {
    shuffling.value = false
  }
}

function go(url) {
  uni.navigateTo({ url })
}

function goTab(url) {
  uni.switchTab({ url })
}

function recordPick(card, mealTypeValue = null) {
  if (card && card.foodId) {
    const mt = Number(mealTypeValue)
    const suffix = mt >= 1 && mt <= 4 ? `&mealType=${mt}` : ''
    go(`/pages/edit/edit?foodId=${card.foodId}${suffix}`)
  } else {
    go('/pages/edit/edit')
  }
}

function openTaste() {
  uni.setStorageSync('sg_recommend_tab', 'taste')
  goTab('/pages/recommend/recommend')
}

onShow(load)
onPullDownRefresh(async () => {
  await load()
  uni.stopPullDownRefresh()
})
</script>

<template>
  <view class="screen home" :style="bgStyle">
    <view class="page">
      <view class="topbar">
        <view class="hello">
          <text class="date">{{ home ? home.date + ' · ' + home.weekday : '今天' }}</text>
          <text class="greeting display">{{ home ? home.greeting : '正在准备今天的一餐' }}</text>
        </view>
        <view class="avatar" @tap="goTab('/pages/mine/mine')">
          <text>{{ initial }}</text>
        </view>
      </view>

      <view class="meal-row">
        <text class="meal-caption">餐次</text>
        <picker mode="selector" :range="MEAL_LABELS" :value="mealIndex" @change="onMealChange">
          <view class="meal-trigger">
            <text class="meal-current display">{{ mealLabel }}</text>
            <text class="meal-caret">▾</text>
          </view>
        </picker>
        <text class="meal-note">{{ mealNoteText }}</text>
      </view>

      <view v-if="home" class="weather">
        <text class="temp display">{{ home.weather.temperature }}°</text>
        <view class="weather-info">
          <text class="weather-text">{{ home.weather.city }} · {{ home.weather.text }}</text>
          <text class="muted">湿度 {{ home.weather.humidity }}% · {{ home.weather.wind }}</text>
          <text class="weather-tip">{{ home.weather.tip }}</text>
        </view>
      </view>

      <view v-if="home && home.showWeekSpending" class="spend">
        <view class="between spend-head">
          <text class="kicker">本周伙食</text>
          <text class="count">{{ home.weekMealCount }} 餐</text>
        </view>
        <view class="amount-row">
          <text class="amount display">￥{{ Number(home.weekSpending).toFixed(1) }}</text>
          <text class="budget"> / {{ home.weeklyBudget ? '￥' + Number(home.weeklyBudget).toFixed(0) : '未设预算' }}</text>
        </view>
        <view class="bar">
          <view class="bar-inner" :style="{ width: budgetPercent + '%' }" />
        </view>
        <text class="muted small">已用预算 {{ budgetPercent }}%</text>
      </view>

      <view v-if="home && home.todayPick && home.todayPick.pick" class="hero" :class="{ 'fade-in': !shuffling }">
        <view class="between">
          <text class="kicker">{{ manualMeal ? mealLabel + '推荐' : '现在 · ' + mealLabel + '推荐' }}</text>
          <text class="tag">今天第 {{ home.todayMealCount + 1 }} 餐</text>
        </view>
        <text class="hero-name display">{{ home.todayPick.pick.name }}</text>
        <view class="hero-meta">
          <text>{{ home.todayPick.pick.merchantName }}</text>
          <text class="dot-sep">/</text>
          <text>￥{{ Number(home.todayPick.pick.price || 0).toFixed(0) }}</text>
          <text class="dot-sep">/</text>
          <text>{{ home.todayPick.pick.kind === 'COMBO' ? '套餐' : '单品' }}</text>
        </view>
        <text class="hero-reason">{{ home.todayPick.pick.reason }}</text>
        <view v-if="home.todayPick.alternatives && home.todayPick.alternatives.length" class="alts">
          <text class="muted">备选：</text>
          <text v-for="alt in home.todayPick.alternatives" :key="alt.foodId" class="alt" @tap="recordPick(alt, home.mealType)">
            {{ alt.name }}
          </text>
        </view>
        <view class="hero-actions">
          <button class="btn line half" :disabled="shuffling" @tap="shuffle">
            {{ shuffling ? '换…' : '换一个' }}
          </button>
          <button class="btn primary half" @tap="recordPick(home.todayPick.pick, home.mealType)">就吃这个</button>
        </view>
      </view>

      <view v-else-if="!home && loading" class="hero">
        <view class="skeleton sk-line lg" />
        <view class="skeleton sk-line" />
        <view class="skeleton sk-line short" />
      </view>

      <view class="quick">
        <view class="quick-item" @tap="go('/pages/edit/edit')">
          <text class="quick-icon">＋</text>
          <text class="quick-name">记一餐</text>
        </view>
        <view class="quick-item" @tap="go('/pages/records/records')">
          <text class="quick-icon">录</text>
          <text class="quick-name">全部记录</text>
        </view>
        <view class="quick-item" @tap="openTaste">
          <text class="quick-icon">味</text>
          <text class="quick-name">口味画像</text>
        </view>
      </view>

      <template v-if="home">
        <view v-for="(group, index) in home.recent" :key="index">
          <view v-if="group.items.length" class="section-title">
            <text>{{ index === 0 ? '最近午饭' : '最近晚饭' }}</text>
            <text class="more" @tap="go('/pages/records/records')">全部记录</text>
          </view>
          <view v-if="group.items.length" class="card">
            <FoodCard
              v-for="(item, i) in group.items"
              :key="i"
              :card="item"
              :index="i"
              @pick="recordPick"
            />
          </view>
        </view>

        <view class="section-title">
          <text>饭桌小知识</text>
          <text class="more">每天换一批</text>
        </view>
        <view class="feed">
          <view v-for="feed in home.feeds" :key="feed.id" class="feed-card">
            <view class="between">
              <text class="feed-cat">{{ feed.category }}</text>
              <text class="muted">{{ feed.source }}</text>
            </view>
            <text class="feed-title">{{ feed.title }}</text>
            <text class="feed-content">{{ feed.content }}</text>
          </view>
        </view>

        <view v-if="rank.length" class="section-title">
          <text>本周餐桌榜</text>
          <text class="more">按记录次数</text>
        </view>
        <view v-if="rank.length" class="card rank">
          <view v-for="item in rank" :key="item.rank" class="rank-row">
            <text class="rank-no display">{{ item.rank }}</text>
            <text class="rank-name">{{ item.nickname }}{{ item.me ? '（我）' : '' }}</text>
            <text class="muted">{{ item.count }} 次</text>
          </view>
        </view>
      </template>
    </view>
  </view>
</template>

<style scoped>
.home {
  padding-bottom: 20rpx;
}

.topbar {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  padding: 46rpx 0 26rpx;
  border-bottom: 1rpx solid var(--line);
}

.hello {
  display: flex;
  flex-direction: column;
  gap: 10rpx;
}

.date {
  font-size: 21rpx;
  letter-spacing: 2rpx;
  color: var(--muted);
}

.greeting {
  font-size: 44rpx;
  font-weight: 600;
  line-height: 1.35;
  letter-spacing: 1rpx;
}

.avatar {
  width: 72rpx;
  height: 72rpx;
  border-radius: 50%;
  border: 1rpx solid var(--line);
  background: transparent;
  color: var(--primary);
  display: flex;
  align-items: center;
  justify-content: center;
  font-family: 'Songti SC', 'Noto Serif SC', serif;
  font-size: 30rpx;
  font-weight: 600;
  flex-shrink: 0;
}

.meal-row {
  display: flex;
  align-items: baseline;
  gap: 16rpx;
  padding: 18rpx 0 20rpx;
}

.meal-caption {
  font-size: 20rpx;
  letter-spacing: 3rpx;
  color: var(--muted);
}

.meal-trigger {
  display: flex;
  align-items: baseline;
  gap: 8rpx;
  border-bottom: 1rpx solid var(--line);
  padding-bottom: 2rpx;
}

.meal-current {
  font-size: 30rpx;
  font-weight: 600;
  color: var(--primary);
}

.meal-caret {
  font-size: 18rpx;
  color: var(--primary);
}

.meal-note {
  margin-left: auto;
  font-size: 20rpx;
  letter-spacing: 1rpx;
  color: var(--muted);
}

.weather {
  display: flex;
  align-items: flex-start;
  gap: 26rpx;
  padding: 28rpx 0;
  border-bottom: 1rpx solid var(--line);
}

.temp {
  font-size: 68rpx;
  line-height: 1;
  color: var(--primary);
  font-weight: 600;
}

.weather-info {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 6rpx;
  padding-top: 2rpx;
}

.weather-text {
  font-size: 27rpx;
  font-weight: 600;
}

.weather-tip {
  margin-top: 8rpx;
  font-size: 23rpx;
  line-height: 1.6;
  color: var(--muted);
}

.spend {
  padding: 30rpx 0 26rpx;
  border-bottom: 1rpx solid var(--line);
}

.spend-head {
  margin-bottom: 8rpx;
}

.kicker {
  font-size: 21rpx;
  letter-spacing: 3rpx;
  color: var(--primary);
}

.count {
  font-size: 22rpx;
  color: var(--muted);
}

.amount-row {
  display: flex;
  align-items: baseline;
  gap: 8rpx;
}

.amount {
  font-size: 56rpx;
  font-weight: 600;
  line-height: 1.2;
}

.budget {
  font-size: 24rpx;
  color: var(--muted);
}

.bar {
  height: 4rpx;
  background: var(--line);
  margin: 20rpx 0 12rpx;
  overflow: hidden;
}

.bar-inner {
  height: 100%;
  background: var(--primary);
  transition: width 0.4s ease;
}

.small {
  font-size: 22rpx;
}

.hero {
  padding: 30rpx 0 28rpx;
  border-top: 2rpx solid var(--text);
  border-bottom: 1rpx solid var(--line);
  margin-top: 26rpx;
}

.hero-name {
  display: block;
  margin-top: 22rpx;
  font-size: 56rpx;
  font-weight: 600;
  line-height: 1.3;
  letter-spacing: 1rpx;
}

.hero-meta {
  margin-top: 12rpx;
  font-size: 24rpx;
  color: var(--muted);
}

.dot-sep {
  margin: 0 12rpx;
  color: var(--line);
}

.hero-reason {
  display: block;
  margin-top: 20rpx;
  font-size: 26rpx;
  line-height: 1.75;
  color: var(--text);
  opacity: 0.86;
}

.alts {
  margin-top: 18rpx;
  font-size: 23rpx;
}

.alt {
  color: var(--primary);
  margin-right: 20rpx;
  border-bottom: 1rpx solid var(--primary);
  padding-bottom: 2rpx;
}

.hero-actions {
  display: flex;
  gap: 18rpx;
  margin-top: 28rpx;
}

.half {
  flex: 1;
}

.sk-line {
  height: 26rpx;
  margin: 18rpx 0;
  background: var(--line);
}

.sk-line.lg {
  height: 52rpx;
  width: 60%;
}

.sk-line.short {
  width: 40%;
}

.quick {
  display: flex;
  border-top: 1rpx solid var(--line);
  border-bottom: 1rpx solid var(--line);
  margin-top: 26rpx;
}

.quick-item {
  flex: 1;
  padding: 24rpx 0 22rpx;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10rpx;
  border-left: 1rpx solid var(--line);
}

.quick-item:first-child {
  border-left: none;
}

.quick-icon {
  font-family: 'Songti SC', 'Noto Serif SC', serif;
  font-size: 30rpx;
  color: var(--primary);
  line-height: 1;
}

.quick-name {
  font-size: 22rpx;
  color: var(--text);
  letter-spacing: 1rpx;
}

.feed {
  display: flex;
  flex-direction: column;
}

.feed-card {
  padding: 26rpx 0;
  border-bottom: 1rpx solid var(--line);
}

.feed-card:last-child {
  border-bottom: none;
}

.feed-cat {
  font-size: 21rpx;
  letter-spacing: 2rpx;
  color: var(--primary);
}

.feed-title {
  display: block;
  margin: 14rpx 0 8rpx;
  font-size: 29rpx;
  font-weight: 600;
  line-height: 1.45;
}

.feed-content {
  font-size: 25rpx;
  line-height: 1.7;
  color: var(--muted);
}

.rank {
  padding: 4rpx 0;
}

.rank-row {
  display: flex;
  align-items: center;
  padding: 18rpx 0;
  border-bottom: 1rpx solid var(--line);
}

.rank-row:last-child {
  border-bottom: none;
}

.rank-no {
  width: 48rpx;
  font-size: 28rpx;
  color: var(--primary);
}

.rank-name {
  flex: 1;
}
</style>
