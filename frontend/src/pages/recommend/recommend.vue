<script setup>
import { ref, computed } from 'vue'
import { onShow, onLoad } from '@dcloudio/uni-app'
import { recommendApi } from '@/api'
import { pageBackground } from '@/theme'
import {
  MEAL_TYPES,
  currentMealType,
  getMealState,
  setMealType,
  clearMealType,
  mealLabel,
  mealNote
} from '@/meal'
import FoodCard from '@/components/FoodCard.vue'
import EmptyState from '@/components/EmptyState.vue'

const TABS = [
  { id: 'random', label: '随机' },
  { id: 'ai', label: 'AI 推荐' },
  { id: 'taste', label: '口味画像' },
  { id: 'recent', label: '最近' }
]
const MEAL_OPTIONS = [{ value: 0, label: '自动（按时间）' }, ...MEAL_TYPES]
const MEAL_LABELS = MEAL_OPTIONS.map((item) => item.label)

const tab = ref('random')
const mealType = ref(currentMealType())
const mealNoteText = ref(mealNote())
const manualMeal = ref(manualValue())
const randomResult = ref(null)
const loadingRandom = ref(false)
const recentResult = ref(null)
const tasteResult = ref(null)
const aiResult = ref(null)
const aiForm = ref({ mood: '', budget: '' })
const loadingAi = ref(false)
const bgStyle = computed(() => pageBackground())

function manualValue() {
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
  manualMeal.value = manualValue()
}

onLoad((options) => {
  if (options && options.tab) tab.value = options.tab
})

onShow(() => {
  const pending = uni.getStorageSync('sg_recommend_tab')
  if (pending) {
    uni.removeStorageSync('sg_recommend_tab')
    tab.value = pending
  }
  refreshMeal()
  if (tab.value === 'random') loadRandom()
  if (tab.value === 'recent') loadRecent()
  if (tab.value === 'taste') loadTaste()
})

function switchTab(id) {
  tab.value = id
  if (id === 'random') loadRandom()
  if (id === 'recent') loadRecent()
  if (id === 'taste') loadTaste()
}

async function loadRandom() {
  loadingRandom.value = true
  try {
    randomResult.value = await recommendApi.random(mealType.value)
  } finally {
    loadingRandom.value = false
  }
}

async function loadRecent() {
  recentResult.value = await recommendApi.recent(mealType.value)
}

async function loadTaste() {
  tasteResult.value = await recommendApi.taste()
}

async function askAi() {
  if (loadingAi.value) return
  loadingAi.value = true
  try {
    aiResult.value = await recommendApi.ai({
      mealType: mealType.value,
      mood: aiForm.value.mood,
      budget: aiForm.value.budget ? Number(aiForm.value.budget) : null
    })
  } finally {
    loadingAi.value = false
  }
}

function onMealChange(e) {
  const option = MEAL_OPTIONS[Number(e.detail.value)]
  if (!option || option.value === 0) {
    clearMealType()
  } else {
    setMealType(option.value)
  }
  refreshMeal()
  if (tab.value === 'random') loadRandom()
  if (tab.value === 'recent') loadRecent()
}

function recordPick(card, mealTypeValue = null) {
  if (card && card.foodId) {
    const mt = Number(mealTypeValue || mealType.value)
    const suffix = mt >= 1 && mt <= 4 ? `&mealType=${mt}` : ''
    uni.navigateTo({ url: `/pages/edit/edit?foodId=${card.foodId}${suffix}` })
  } else {
    uni.navigateTo({ url: '/pages/edit/edit' })
  }
}

function go(url) {
  uni.navigateTo({ url })
}

function goTab(url) {
  uni.switchTab({ url })
}
</script>

<template>
  <view class="screen" :style="bgStyle">
    <view class="page">
      <view class="masthead">
        <view class="mast-left">
          <text class="kicker">今天</text>
          <text class="mast-title display">吃什么</text>
        </view>
        <picker mode="selector" :range="MEAL_LABELS" :value="mealIndex" @change="onMealChange">
          <view class="meal-picker">
            <view class="meal-line">
              <text class="meal-current display">{{ mealLabel(mealType) }}</text>
              <text class="meal-caret">▾</text>
            </view>
            <text class="meal-note">{{ mealNoteText }}</text>
          </view>
        </picker>
      </view>

      <view class="tabs">
        <view
          v-for="item in TABS"
          :key="item.id"
          class="tab"
          :class="{ active: tab === item.id }"
          @tap="switchTab(item.id)"
        >{{ item.label }}</view>
      </view>

      <template v-if="tab === 'random'">
        <view v-if="randomResult && randomResult.pick" class="pick fade-in">
          <text class="kicker">就它了</text>
          <text class="pick-name display">{{ randomResult.pick.name }}</text>
          <view class="pick-meta">
            <text>{{ randomResult.pick.merchantName }}</text>
            <text class="sep">/</text>
            <text>￥{{ Number(randomResult.pick.price || 0).toFixed(0) }}</text>
            <text class="sep">/</text>
            <text>{{ randomResult.pick.kind === 'COMBO' ? '套餐' : '单品' }}</text>
          </view>
          <text class="pick-reason">{{ randomResult.pick.reason }}</text>
          <view class="actions">
            <button class="btn line half" :disabled="loadingRandom" @tap="loadRandom">再换一个</button>
            <button class="btn primary half" @tap="recordPick(randomResult.pick)">记这一餐</button>
          </view>
        </view>
        <view v-else-if="randomResult" class="pick-empty">
          <EmptyState :text="randomResult.tip" action="去食品库添加" @action="goTab('/pages/catalog/catalog')" />
        </view>

        <view v-if="randomResult && randomResult.alternatives.length" class="section-title">
          <text>还可以考虑</text>
        </view>
        <view v-if="randomResult && randomResult.alternatives.length" class="list">
          <FoodCard
            v-for="(item, i) in randomResult.alternatives"
            :key="i"
            :card="item"
            :index="i + 1"
            @pick="recordPick"
          />
        </view>
      </template>

      <template v-if="tab === 'ai'">
        <view class="ai-form">
          <text class="field-title">现在想吃什么感觉</text>
          <input v-model="aiForm.mood" class="input" placeholder="想吃辣、清淡一点、想省钱" />
          <text class="field-title">预算（元）</text>
          <input v-model="aiForm.budget" class="input" type="digit" placeholder="不填就不限" />
          <button class="btn primary ask" :disabled="loadingAi" @tap="askAi">
            {{ loadingAi ? '正在想…' : '让食光推荐' }}
          </button>
        </view>

        <view v-if="aiResult" class="result fade-in">
          <text class="result-summary display">{{ aiResult.summary }}</text>
          <view v-if="aiResult.rules && aiResult.rules.length" class="rule-row">
            <text v-for="rule in aiResult.rules" :key="rule" class="rule">{{ rule }}</text>
          </view>
          <text class="source" :class="{ fallback: aiResult.fallback }">
            {{ aiResult.fallback ? '规则推荐 · 未调用模型' : 'DeepSeek · 按口味与天气推荐' }}
          </text>
          <view class="list">
            <FoodCard
              v-for="(item, i) in aiResult.items"
              :key="i"
              :card="item"
              :index="i"
              @pick="recordPick"
            />
          </view>
        </view>
      </template>

      <template v-if="tab === 'taste'">
        <view v-if="tasteResult" class="taste-head">
          <text class="kicker">口味画像</text>
          <text class="taste-summary">{{ tasteResult.summary }}</text>
          <view class="favorites">
            <text v-for="name in tasteResult.favorites" :key="name" class="favorite">{{ name }}</text>
          </view>
        </view>
        <view
          v-for="(cluster, i) in (tasteResult ? tasteResult.clusters : [])"
          :key="i"
          class="cluster fade-in"
        >
          <view class="between">
            <text class="cluster-name display">{{ cluster.label }}</text>
            <text class="muted">{{ cluster.count }} 次</text>
          </view>
          <text class="cluster-desc">{{ cluster.description }} · {{ cluster.mealHint }}</text>
          <view class="cluster-foods">
            <text v-for="food in cluster.foods.slice(0, 6)" :key="food" class="food">{{ food }}</text>
          </view>
        </view>
        <view v-if="tasteResult && !tasteResult.totalRecords" class="pick-empty">
          <EmptyState text="先记几笔，画像会自动长出来" action="去记录" @action="go('/pages/records/records')" />
        </view>
      </template>

      <template v-if="tab === 'recent'">
        <view v-if="recentResult" class="recent">
          <text class="summary">{{ recentResult.summary }}</text>
          <view class="list">
            <FoodCard
              v-for="(item, i) in recentResult.items"
              :key="i"
              :card="item"
              :index="i"
              @pick="recordPick"
            />
          </view>
          <EmptyState v-if="!recentResult.items.length" text="这个餐次还没有记录" />
        </view>
      </template>
    </view>
  </view>
</template>

<style scoped>
.masthead {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 24rpx;
  padding: 22rpx 0 26rpx;
  border-bottom: 1rpx solid var(--line);
}

.mast-left {
  display: flex;
  flex-direction: column;
  gap: 10rpx;
}

.kicker {
  font-size: 21rpx;
  letter-spacing: 3rpx;
  color: var(--primary);
}

.mast-title {
  font-size: 46rpx;
  font-weight: 600;
  line-height: 1.2;
}

.meal-picker {
  display: flex;
  flex-direction: column;
  align-items: flex-end;
  gap: 6rpx;
  padding-top: 4rpx;
}

.meal-line {
  display: flex;
  align-items: baseline;
  gap: 10rpx;
}

.meal-current {
  font-size: 34rpx;
  font-weight: 600;
  color: var(--primary);
}

.meal-caret {
  font-size: 20rpx;
  color: var(--primary);
}

.meal-note {
  font-size: 20rpx;
  color: var(--muted);
  letter-spacing: 1rpx;
}

.tabs {
  display: flex;
  border-bottom: 1rpx solid var(--line);
  margin: 4rpx 0 28rpx;
}

.tab {
  flex: 1;
  text-align: center;
  padding: 18rpx 0;
  font-size: 24rpx;
  color: var(--muted);
  position: relative;
}

.tab.active {
  color: var(--text);
  font-weight: 600;
}

.tab.active::after {
  content: '';
  position: absolute;
  left: 30%;
  right: 30%;
  bottom: -1rpx;
  height: 2rpx;
  background: var(--primary);
}

.pick {
  padding: 26rpx 0 28rpx;
  border-top: 2rpx solid var(--text);
  border-bottom: 1rpx solid var(--line);
}

.pick-name {
  display: block;
  margin-top: 20rpx;
  font-size: 54rpx;
  font-weight: 600;
  line-height: 1.25;
}

.pick-meta {
  margin-top: 12rpx;
  font-size: 24rpx;
  color: var(--muted);
}

.sep {
  margin: 0 12rpx;
  color: var(--line);
}

.pick-reason {
  display: block;
  margin-top: 20rpx;
  font-size: 26rpx;
  line-height: 1.75;
  color: var(--text);
  opacity: 0.86;
}

.actions {
  display: flex;
  gap: 18rpx;
  margin-top: 28rpx;
}

.half {
  flex: 1;
}

.pick-empty {
  border-top: 1rpx solid var(--line);
  border-bottom: 1rpx solid var(--line);
}

.list {
  border-top: 1rpx solid var(--line);
}

.ai-form {
  padding: 6rpx 0 4rpx;
}

.field-title {
  display: block;
  font-size: 23rpx;
  letter-spacing: 2rpx;
  color: var(--muted);
  margin: 26rpx 0 12rpx;
}

.ai-form .field-title:first-child {
  margin-top: 4rpx;
}

.ask {
  margin-top: 32rpx;
}

.result {
  margin-top: 40rpx;
  padding-top: 24rpx;
  border-top: 2rpx solid var(--text);
}

.result-summary {
  display: block;
  font-size: 34rpx;
  font-weight: 600;
  line-height: 1.55;
}

.rule-row {
  display: flex;
  flex-wrap: wrap;
  margin-top: 16rpx;
}

.rule {
  margin: 0 10rpx 10rpx 0;
  padding: 6rpx 16rpx;
  border: 1rpx solid var(--line);
  font-size: 21rpx;
  color: var(--muted);
  letter-spacing: 1rpx;
}

.source {
  display: block;
  margin: 12rpx 0 8rpx;
  font-size: 21rpx;
  letter-spacing: 1rpx;
  color: var(--primary);
}

.source.fallback {
  color: var(--muted);
}

.taste-head {
  padding: 22rpx 0 26rpx;
  border-top: 2rpx solid var(--text);
  border-bottom: 1rpx solid var(--line);
}

.taste-summary {
  display: block;
  margin-top: 16rpx;
  font-size: 26rpx;
  line-height: 1.8;
  color: var(--text);
  opacity: 0.86;
}

.favorites {
  margin-top: 20rpx;
}

.favorite {
  display: inline-block;
  margin: 0 18rpx 8rpx 0;
  font-size: 23rpx;
  color: var(--primary);
  border-bottom: 1rpx solid var(--primary);
  padding-bottom: 2rpx;
}

.cluster {
  padding: 26rpx 0;
  border-bottom: 1rpx solid var(--line);
}

.cluster-name {
  font-size: 32rpx;
  font-weight: 600;
}

.cluster-desc {
  display: block;
  margin-top: 10rpx;
  font-size: 23rpx;
  color: var(--muted);
  line-height: 1.6;
}

.cluster-foods {
  margin-top: 16rpx;
  display: flex;
  flex-wrap: wrap;
}

.food {
  margin: 0 12rpx 10rpx 0;
  padding: 4rpx 14rpx;
  border: 1rpx solid var(--line);
  font-size: 21rpx;
  color: var(--text);
  opacity: 0.8;
}

.summary {
  display: block;
  padding: 22rpx 0 6rpx;
  font-size: 26rpx;
  line-height: 1.7;
  color: var(--muted);
}

.recent {
  padding-top: 4rpx;
}
</style>
