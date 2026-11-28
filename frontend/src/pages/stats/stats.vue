<script setup>
import { ref, computed } from 'vue'
import { onLoad, onShow } from '@dcloudio/uni-app'
import { statsApi } from '@/api'
import { pageBackground } from '@/theme'
import EmptyState from '@/components/EmptyState.vue'

const PRESETS = [
  { id: 'week', label: '本周' },
  { id: 'month', label: '本月' },
  { id: 'custom', label: '自定义' }
]
const MEAL_TYPE_NAMES = { 1: '早餐', 2: '午餐', 3: '晚餐', 4: '加餐' }

const preset = ref('week')
const from = ref('')
const to = ref('')
const data = ref(null)
const loading = ref(true)
const exporting = ref(false)
const earliest = ref('')
const detail = ref(null)
const detailLoading = ref(false)
const openedDate = ref('')
const bgStyle = computed(() => pageBackground())

const overview = computed(() => (data.value ? data.value.overview : null))
const daily = computed(() => (data.value ? data.value.daily : []))
const merchants = computed(() => (data.value ? data.value.merchants : []))
const foods = computed(() => (data.value ? data.value.foods : []))
const mealTypes = computed(() => (data.value ? data.value.mealTypes : []))
const hasRecords = computed(() => Number(overview.value ? overview.value.mealCount : 0) > 0)
const maxDaily = computed(() => {
  const values = daily.value.map((d) => Number(d.amount || 0))
  return Math.max(1, ...values)
})
const maxMerchant = computed(() => {
  const values = merchants.value.map((m) => Number(m.amount || 0))
  return Math.max(1, ...values)
})
const maxFood = computed(() => {
  const values = foods.value.map((f) => Number(f.amount || 0))
  return Math.max(1, ...values)
})
const totalMealType = computed(() => mealTypes.value.reduce((sum, t) => sum + Number(t.mealCount || 0), 0))
const budgetPercent = computed(() => {
  if (!overview.value || overview.value.budgetPercent === null || overview.value.budgetPercent === undefined) {
    return null
  }
  return overview.value.budgetPercent
})
const budgetWidth = computed(() => {
  if (budgetPercent.value === null) return 0
  return Math.max(0, Math.min(100, budgetPercent.value))
})
const exportFrom = ref('')
const exportTo = ref('')

function localDate(d) {
  const y = d.getFullYear()
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${y}-${m}-${day}`
}

function money(value) {
  return Number(value || 0).toFixed(2)
}

function dayLabel(day) {
  return day ? day.slice(5) : ''
}

function weekdayOf(week) {
  return ['一', '二', '三', '四', '五', '六', '日'][(week || 1) - 1]
}

function rangeParams() {
  if (preset.value === 'custom') {
    if (!from.value || !to.value) return null
    if (from.value > to.value) {
      uni.showToast({ title: '开始日期不能晚于结束日期', icon: 'none' })
      return null
    }
    return { from: from.value, to: to.value }
  }
  return { preset: preset.value }
}

async function load() {
  const params = rangeParams()
  if (!params) {
    loading.value = false
    return
  }
  loading.value = true
  try {
    data.value = await statsApi.stats(params)
    exportFrom.value = data.value.overview.from
    exportTo.value = data.value.overview.to
    if (!earliest.value) {
      try {
        const result = await statsApi.earliest()
        earliest.value = result.earliest || ''
      } catch (e) {
        earliest.value = ''
      }
    }
  } finally {
    loading.value = false
  }
}

function selectPreset(id) {
  preset.value = id
  if (id === 'custom') {
    if (!from.value) {
      const today = new Date()
      from.value = localDate(new Date(today.getTime() - 29 * 86400000))
      to.value = localDate(today)
    }
    return
  }
  load()
}

function onFromChange(e) {
  from.value = e.detail.value
  load()
}

function onToChange(e) {
  to.value = e.detail.value
  load()
}

async function openDay(item) {
  if (!item) return
  openedDate.value = item.day
  detail.value = null
  detailLoading.value = true
  try {
    detail.value = await statsApi.day(item.day)
  } finally {
    detailLoading.value = false
  }
}

function closeDetail() {
  detail.value = null
  openedDate.value = ''
}

async function exportData() {
  if (exporting.value) return
  if (!exportFrom.value || !exportTo.value) {
    uni.showToast({ title: '请选择导出区间', icon: 'none' })
    return
  }
  if (exportFrom.value > exportTo.value) {
    uni.showToast({ title: '开始日期不能晚于结束日期', icon: 'none' })
    return
  }
  exporting.value = true
  try {
    const path = await statsApi.export(exportFrom.value, exportTo.value)
    // #ifdef H5
    window.open(path)
    // #endif
    // #ifndef H5
    uni.openDocument({
      filePath: path,
      fileType: 'xlsx',
      showMenu: true,
      success: () => {},
      fail: () => uni.showToast({ title: '已保存，可在文件中查看', icon: 'none' })
    })
    // #endif
  } finally {
    exporting.value = false
  }
}

function onExportFromChange(e) {
  exportFrom.value = e.detail.value
}

function onExportToChange(e) {
  exportTo.value = e.detail.value
}

function addMeal() {
  uni.navigateTo({ url: '/pages/edit/edit' })
}

const pendingDate = ref('')

onLoad((query) => {
  if (query && query.date) {
    pendingDate.value = query.date
  }
})

onShow(async () => {
  const target = pendingDate.value || uni.getStorageSync('sg_stats_date')
  pendingDate.value = ''
  if (target) {
    uni.removeStorageSync('sg_stats_date')
    preset.value = 'custom'
    from.value = target
    to.value = target
    await load()
    if (data.value) {
      const item = data.value.daily.find((d) => d.day === target)
      openDay(item || { day: target })
    }
    return
  }
  await load()
})
</script>

<template>
  <view class="screen" :style="bgStyle">
    <view class="page">
      <view class="range">
        <view
          v-for="item in PRESETS"
          :key="item.id"
          class="range-item"
          :class="{ active: preset === item.id }"
          @tap="selectPreset(item.id)"
        >{{ item.label }}</view>
      </view>

      <view v-if="preset === 'custom'" class="custom card flat">
        <view class="row between">
          <picker mode="date" :value="from" @change="onFromChange">
            <view class="date-box">
              <text class="muted">开始</text>
              <text>{{ from || '选择日期' }}</text>
            </view>
          </picker>
          <text class="muted">至</text>
          <picker mode="date" :value="to" @change="onToChange">
            <view class="date-box">
              <text class="muted">结束</text>
              <text>{{ to || '选择日期' }}</text>
            </view>
          </picker>
        </view>
      </view>

      <view v-if="overview" class="hero card fade-in">
        <view class="between">
          <view class="col">
            <text class="muted">{{ overview.from }} 至 {{ overview.to }}</text>
            <view class="amount-row">
              <text class="amount">￥{{ money(overview.amount) }}</text>
            </view>
            <text class="muted">共 {{ overview.mealCount }} 餐 · 每餐均 ￥{{ money(overview.averagePerMeal) }}</text>
          </view>
          <view class="hero-right">
            <text class="hero-num">{{ overview.mealCount }}</text>
            <text class="muted">餐记录</text>
          </view>
        </view>

        <view v-if="budgetPercent !== null && preset === 'week'" class="budget">
          <view class="row between budget-head">
            <text class="muted">预算 ￥{{ money(overview.weeklyBudget) }}</text>
            <text class="budget-pct" :class="{ over: budgetPercent > 100 }">{{ budgetPercent }}%</text>
          </view>
          <view class="budget-track">
            <view class="budget-fill" :class="{ over: budgetPercent > 100 }" :style="{ width: budgetWidth + '%' }" />
          </view>
        </view>
      </view>

      <view v-if="!hasRecords && !loading" class="card empty-card">
        <EmptyState text="这段时间还没有吃饭记录" action="记一餐" @action="addMeal" />
      </view>

      <template v-if="daily.length">
        <view class="section-title">
          <text>每日花费</text>
          <text class="more">点柱看当天</text>
        </view>
        <view class="card chart-card">
          <scroll-view scroll-x :show-scrollbar="false" class="chart-scroll">
            <view class="chart">
              <view
                v-for="item in daily"
                :key="item.day"
                class="day"
                :class="{ active: openedDate === item.day, dim: Number(item.amount) === 0 }"
                @tap="openDay(item)"
              >
                <text class="day-amount">{{ Number(item.amount) > 0 ? Number(item.amount).toFixed(0) : '' }}</text>
                <view class="day-track">
                  <view
                    class="day-fill"
                    :style="{ height: Math.max(4, (Number(item.amount || 0) / maxDaily) * 150) + 'rpx' }"
                  />
                </view>
                <text class="day-week">周{{ weekdayOf(item.week) }}</text>
                <text class="day-date">{{ dayLabel(item.day) }}</text>
              </view>
            </view>
          </scroll-view>
        </view>
      </template>

      <template v-if="merchants.length">
        <view class="section-title"><text>商户排行</text></view>
        <view class="card rank-card">
          <view v-for="(item, index) in merchants" :key="item.name" class="rank-row">
            <view class="rank-no" :class="{ top: index === 0 }">{{ index + 1 }}</view>
            <view class="rank-body">
              <view class="row between">
                <text class="rank-name">{{ item.name }}</text>
                <text class="rank-money">￥{{ money(item.amount) }}</text>
              </view>
              <view class="rank-track">
                <view class="rank-fill" :style="{ width: Math.max(4, (Number(item.amount || 0) / maxMerchant) * 100) + '%' }" />
              </view>
              <text class="muted">{{ item.mealCount }} 餐</text>
            </view>
          </view>
        </view>
      </template>

      <template v-if="foods.length">
        <view class="section-title"><text>常吃菜品</text></view>
        <view class="card rank-card">
          <view v-for="(item, index) in foods" :key="item.name" class="rank-row">
            <view class="rank-no" :class="{ top: index === 0 }">{{ index + 1 }}</view>
            <view class="rank-body">
              <view class="row between">
                <text class="rank-name">{{ item.name }}</text>
                <text class="rank-money">￥{{ money(item.amount) }}</text>
              </view>
              <view class="rank-track">
                <view class="rank-fill accent" :style="{ width: Math.max(4, (Number(item.amount || 0) / maxFood) * 100) + '%' }" />
              </view>
              <text class="muted">{{ item.mealCount }} 次</text>
            </view>
          </view>
        </view>
      </template>

      <template v-if="totalMealType">
        <view class="section-title"><text>餐次分布</text></view>
        <view class="card mealtype-card">
          <view class="mealtype-bar">
            <view
              v-for="item in mealTypes"
              :key="item.type"
              class="mealtype-seg"
              :style="{ width: (Number(item.mealCount) / totalMealType) * 100 + '%' }"
            />
          </view>
          <view class="mealtype-legend">
            <view v-for="(item, index) in mealTypes" :key="item.type" class="legend-item">
              <view class="dot" :class="'d' + index" />
              <text>{{ MEAL_TYPE_NAMES[item.type] || '其他' }} {{ item.mealCount }} 餐</text>
            </view>
          </view>
        </view>
      </template>

      <view class="section-title"><text>导出数据</text></view>
      <view class="card export-card">
        <view class="row between">
          <picker mode="date" :value="exportFrom" @change="onExportFromChange">
            <view class="date-box small">
              <text class="muted">开始</text>
              <text>{{ exportFrom || '选择' }}</text>
            </view>
          </picker>
          <text class="muted">至</text>
          <picker mode="date" :value="exportTo" @change="onExportToChange">
            <view class="date-box small">
              <text class="muted">结束</text>
              <text>{{ exportTo || '选择' }}</text>
            </view>
          </picker>
        </view>
        <button class="btn ghost export-btn" :disabled="exporting" @tap="exportData">
          {{ exporting ? '正在导出…' : '导出 Excel（xlsx）' }}
        </button>
        <text class="muted export-tip">
          记录默认保留近半年，更早的数据请先导出再清理{{ earliest ? '；最早一条记录：' + earliest : '' }}
        </text>
      </view>
    </view>

    <view v-if="detail || detailLoading" class="sheet-mask" @tap="closeDetail">
      <view class="sheet" @tap.stop>
        <view class="sheet-head">
          <view class="col">
            <text class="sheet-title">{{ openedDate }}</text>
            <text class="muted" v-if="detail">{{ detail.count }} 餐 · ￥{{ money(detail.amount) }}</text>
          </view>
          <text class="sheet-close" @tap="closeDetail">关闭</text>
        </view>
        <view v-if="detailLoading" class="sheet-loading">加载中…</view>
        <view v-else-if="detail && detail.records.length" class="sheet-list">
          <view v-for="item in detail.records" :key="item.id" class="sheet-row">
            <view class="col">
              <text class="sheet-food">{{ item.foodName }}</text>
              <text class="muted">{{ item.merchantName }} · {{ MEAL_TYPE_NAMES[item.mealType] || '其他' }} · {{ item.eatenAt.slice(11) }}</text>
            </view>
            <view class="col end">
              <text class="sheet-money">￥{{ money(item.amount) }}</text>
              <text v-if="item.rating" class="sheet-stars">{{ '★'.repeat(item.rating) }}</text>
            </view>
          </view>
        </view>
        <view v-else class="sheet-loading">这天没有记录</view>
      </view>
    </view>
  </view>
</template>

<style scoped>
.range {
  display: flex;
  border-bottom: 1rpx solid var(--line);
  margin-bottom: 22rpx;
}

.range-item {
  flex: 1;
  text-align: center;
  padding: 16rpx 0;
  font-size: 24rpx;
  color: var(--muted);
  position: relative;
}

.range-item.active {
  color: var(--text);
  font-weight: 600;
}

.range-item.active::after {
  content: '';
  position: absolute;
  left: 32%;
  right: 32%;
  bottom: -1rpx;
  height: 2rpx;
  background: var(--primary);
}

.custom {
  margin-bottom: 20rpx;
}

.date-box {
  display: flex;
  flex-direction: column;
  gap: 4rpx;
  padding: 14rpx 22rpx;
  background: transparent;
  border: 1rpx solid var(--line);
  border-radius: 2rpx;
  font-size: 25rpx;
  color: var(--text);
}

.date-box.small {
  padding: 12rpx 18rpx;
  font-size: 24rpx;
}

.hero {
  margin-top: 4rpx;
}

.amount-row {
  margin: 10rpx 0 6rpx;
}

.amount {
  font-family: 'Songti SC', 'STSong', 'Noto Serif SC', serif;
  font-size: 56rpx;
  font-weight: 600;
  color: var(--primary);
  letter-spacing: 1rpx;
}

.hero-right {
  text-align: right;
}

.hero-num {
  display: block;
  font-family: 'Songti SC', 'STSong', 'Noto Serif SC', serif;
  font-size: 46rpx;
  font-weight: 600;
  color: var(--text);
}

.budget {
  margin-top: 26rpx;
}

.budget-head {
  margin-bottom: 10rpx;
}

.budget-pct {
  font-size: 24rpx;
  color: var(--primary);
  font-weight: 600;
}

.budget-pct.over {
  color: #d94f4f;
}

.budget-track {
  height: 10rpx;
  background: var(--primary-soft);
  border-radius: 2rpx;
  overflow: hidden;
}

.budget-fill {
  height: 100%;
  border-radius: 2rpx;
  background: var(--primary);
  transition: width 0.4s ease;
}

.budget-fill.over {
  background: #d94f4f;
}

.empty-card {
  margin-top: 8rpx;
}

.chart-card {
  padding: 26rpx 20rpx 20rpx;
}

.chart-scroll {
  width: 100%;
}

.chart {
  display: inline-flex;
  align-items: flex-end;
  gap: 6rpx;
  padding: 0 6rpx;
}

.day {
  display: flex;
  flex-direction: column;
  align-items: center;
  width: 62rpx;
  flex-shrink: 0;
}

.day.active .day-fill {
  background: var(--accent);
}

.day.dim {
  opacity: 0.45;
}

.day-amount {
  font-size: 18rpx;
  color: var(--muted);
  height: 26rpx;
}

.day-track {
  width: 40rpx;
  height: 150rpx;
  display: flex;
  align-items: flex-end;
  margin-top: 4rpx;
}

.day-fill {
  width: 100%;
  background: var(--primary);
  border-radius: 2rpx 2rpx 0 0;
  transition: height 0.4s ease;
}

.day-week {
  font-size: 19rpx;
  color: var(--muted);
  margin-top: 8rpx;
}

.day-date {
  font-size: 19rpx;
  color: var(--text);
  opacity: 0.7;
}

.rank-card {
  padding: 8rpx 28rpx;
}

.rank-row {
  display: flex;
  gap: 18rpx;
  padding: 22rpx 0;
  border-bottom: 1rpx solid var(--line);
}

.rank-row:last-child {
  border-bottom: none;
}

.rank-no {
  width: 44rpx;
  height: 44rpx;
  border-radius: 2rpx;
  border: 1rpx solid var(--line);
  background: transparent;
  color: var(--muted);
  font-family: 'Songti SC', 'STSong', 'Noto Serif SC', serif;
  font-size: 22rpx;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  margin-top: 4rpx;
}

.rank-no.top {
  background: var(--primary);
  border-color: var(--primary);
  color: #fffdf9;
}

.rank-body {
  flex: 1;
  min-width: 0;
}

.rank-name {
  font-size: 27rpx;
  font-weight: 600;
}

.rank-money {
  font-family: 'Songti SC', 'STSong', 'Noto Serif SC', serif;
  font-size: 25rpx;
  color: var(--primary);
  font-weight: 600;
}

.rank-track {
  height: 8rpx;
  background: var(--primary-soft);
  border-radius: 2rpx;
  margin: 10rpx 0 8rpx;
  overflow: hidden;
}

.rank-fill {
  height: 100%;
  background: var(--primary);
  border-radius: 2rpx;
}

.rank-fill.accent {
  background: var(--accent);
}

.mealtype-card {
  padding: 30rpx 28rpx;
}

.mealtype-bar {
  display: flex;
  height: 20rpx;
  border-radius: 2rpx;
  overflow: hidden;
  background: var(--primary-soft);
}

.mealtype-seg {
  height: 100%;
}

.mealtype-seg:nth-child(4n + 1) {
  background: var(--primary);
}

.mealtype-seg:nth-child(4n + 2) {
  background: var(--accent);
}

.mealtype-seg:nth-child(4n + 3) {
  background: #8c837a;
}

.mealtype-seg:nth-child(4n + 4) {
  background: #b9b0a6;
}

.mealtype-legend {
  display: flex;
  flex-wrap: wrap;
  gap: 10rpx 28rpx;
  margin-top: 22rpx;
}

.legend-item {
  display: flex;
  align-items: center;
  gap: 10rpx;
  font-size: 23rpx;
  color: var(--muted);
}

.dot {
  width: 16rpx;
  height: 16rpx;
  border-radius: 2rpx;
}

.dot.d0 { background: var(--primary); }
.dot.d1 { background: var(--accent); }
.dot.d2 { background: #8c837a; }
.dot.d3 { background: #b9b0a6; }

.export-card {
  padding: 28rpx;
}

.export-btn {
  margin-top: 24rpx;
}

.export-tip {
  display: block;
  margin-top: 16rpx;
  line-height: 1.6;
}

.sheet-mask {
  position: fixed;
  inset: 0;
  background: rgba(24, 20, 16, 0.42);
  z-index: 60;
  display: flex;
  align-items: flex-end;
}

.sheet {
  width: 100%;
  max-height: 72vh;
  overflow-y: auto;
  background: var(--card-solid);
  border-radius: 0;
  border-top: 2rpx solid var(--text);
  padding: 34rpx 34rpx calc(34rpx + env(safe-area-inset-bottom));
  animation: sheetUp 0.28s ease;
}

@keyframes sheetUp {
  from { transform: translateY(60rpx); opacity: 0.4; }
  to { transform: translateY(0); opacity: 1; }
}

.sheet-head {
  display: flex;
  align-items: flex-start;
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

.sheet-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 22rpx 0;
  border-bottom: 1rpx solid var(--line);
}

.sheet-row:last-child {
  border-bottom: none;
}

.sheet-food {
  font-size: 28rpx;
  font-weight: 600;
}

.end {
  align-items: flex-end;
}

.sheet-money {
  font-family: 'Songti SC', 'STSong', 'Noto Serif SC', serif;
  font-size: 27rpx;
  color: var(--primary);
  font-weight: 600;
}

.sheet-stars {
  font-size: 20rpx;
  color: var(--accent);
  margin-top: 4rpx;
}
</style>
