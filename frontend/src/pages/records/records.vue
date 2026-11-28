<script setup>
import { ref, computed } from 'vue'
import { onShow, onPullDownRefresh } from '@dcloudio/uni-app'
import { mealApi } from '@/api'
import { pageBackground } from '@/theme'
import EmptyState from '@/components/EmptyState.vue'

const MEAL_TYPES = [
  { value: 0, label: '全部' },
  { value: 1, label: '早餐' },
  { value: 2, label: '午餐' },
  { value: 3, label: '晚餐' },
  { value: 4, label: '加餐' }
]
const RANGES = [
  { id: 'week', label: '本周' },
  { id: 'month', label: '本月' },
  { id: 'all', label: '全部' }
]

const mealType = ref(0)
const range = ref('week')
const list = ref([])
const total = ref(0)
const loading = ref(false)
const bgStyle = computed(() => pageBackground())

const groups = computed(() => {
  const map = new Map()
  for (const item of list.value) {
    const day = (item.eatenAt || '').slice(0, 10)
    if (!map.has(day)) {
      map.set(day, { day, label: dayLabel(day), items: [], amount: 0 })
    }
    const group = map.get(day)
    group.items.push(item)
    group.amount += Number(item.amount || 0)
  }
  return Array.from(map.values())
})

function localDate(d) {
  const y = d.getFullYear()
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${y}-${m}-${day}`
}

function dayLabel(day) {
  if (!day) return ''
  const today = new Date()
  const ymd = localDate(today)
  const yesterday = localDate(new Date(today.getTime() - 86400000))
  if (day === ymd) return '今天'
  if (day === yesterday) return '昨天'
  return day.slice(5).replace('-', ' 月 ') + ' 日'
}

function rangeParams() {
  const params = { page: 1, size: 50 }
  if (mealType.value) params.mealType = mealType.value
  const today = new Date()
  if (range.value === 'week') {
    const day = (today.getDay() + 6) % 7
    const monday = new Date(today.getTime() - day * 86400000)
    params.from = localDate(monday)
  } else if (range.value === 'month') {
    params.from = localDate(new Date(today.getFullYear(), today.getMonth(), 1))
  }
  return params
}

async function load() {
  loading.value = true
  try {
    const result = await mealApi.list(rangeParams())
    list.value = result.list
    total.value = result.total
  } finally {
    loading.value = false
  }
}

function selectRange(id) {
  range.value = id
  load()
}

function selectType(value) {
  mealType.value = value
  load()
}

function edit(item) {
  uni.navigateTo({ url: `/pages/edit/edit?id=${item.id}` })
}

function remove(item) {
  uni.showModal({
    title: '删除这条记录？',
    content: `${item.foodName} ￥${Number(item.amount).toFixed(2)}`,
    confirmColor: '#A9542F',
    success: async (res) => {
      if (res.confirm) {
        await mealApi.remove(item.id)
        uni.showToast({ title: '已删除', icon: 'none' })
        load()
      }
    }
  })
}

function add() {
  uni.navigateTo({ url: '/pages/edit/edit' })
}

function timeOf(value) {
  return value ? value.slice(11, 16) : ''
}

onShow(load)
onPullDownRefresh(async () => {
  await load()
  uni.stopPullDownRefresh()
})
</script>

<template>
  <view class="screen" :style="bgStyle">
    <view class="page">
      <view class="filters">
        <view class="range">
          <text
            v-for="item in RANGES"
            :key="item.id"
            class="range-item"
            :class="{ active: range === item.id }"
            @tap="selectRange(item.id)"
          >{{ item.label }}</text>
        </view>
        <view class="row between">
          <view class="types">
            <view
              v-for="item in MEAL_TYPES"
              :key="item.value"
              class="chip"
              :class="{ active: mealType === item.value }"
              @tap="selectType(item.value)"
            >{{ item.label }}</view>
          </view>
          <text class="muted">{{ total }} 条</text>
        </view>
      </view>

      <view v-if="!loading && !list.length" class="card">
        <EmptyState text="这段时间还没有记录" action="记一餐" @action="add" />
      </view>

      <view v-for="group in groups" :key="group.day" class="group">
        <view class="group-head">
          <text class="group-day">{{ group.label }}</text>
          <text class="muted">￥{{ group.amount.toFixed(2) }}</text>
        </view>
        <view class="card list-card">
          <view v-for="item in group.items" :key="item.id" class="record" @tap="edit(item)">
            <view class="time">{{ timeOf(item.eatenAt) }}</view>
            <view class="record-body">
              <view class="row between">
                <text class="food">{{ item.foodName }}</text>
                <text class="money">￥{{ Number(item.amount).toFixed(2) }}</text>
              </view>
              <view class="meta">
                <text>{{ item.merchantName }}</text>
                <text v-if="item.optionSummary" class="option">· {{ item.optionSummary }}</text>
                <text v-if="item.rating" class="stars">
                  {{ '★'.repeat(item.rating) }}
                </text>
              </view>
              <text v-if="item.note" class="note">{{ item.note }}</text>
            </view>
            <view class="del" @tap.stop="remove(item)">删</view>
          </view>
        </view>
      </view>
    </view>

    <view class="fab" @tap="add"><text>+</text></view>
  </view>
</template>

<style scoped>
.filters {
  margin-bottom: 12rpx;
}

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

.types {
  display: flex;
  flex-wrap: wrap;
}

.group {
  margin-bottom: 24rpx;
}

.group-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  padding: 8rpx 2rpx 14rpx;
}

.group-day {
  font-family: 'Songti SC', 'STSong', 'Noto Serif SC', serif;
  font-size: 28rpx;
  font-weight: 600;
  letter-spacing: 1rpx;
}

.list-card {
  padding: 8rpx 28rpx;
}

.record {
  display: flex;
  gap: 20rpx;
  padding: 26rpx 0;
  border-bottom: 1rpx solid var(--line);
}

.record:last-child {
  border-bottom: none;
}

.time {
  width: 78rpx;
  font-family: 'Songti SC', 'STSong', 'Noto Serif SC', serif;
  font-size: 23rpx;
  color: var(--muted);
  padding-top: 5rpx;
}

.record-body {
  flex: 1;
  min-width: 0;
}

.food {
  font-size: 29rpx;
  font-weight: 600;
}

.money {
  font-family: 'Songti SC', 'STSong', 'Noto Serif SC', serif;
  font-size: 26rpx;
  color: var(--primary);
  font-weight: 600;
}

.meta {
  margin-top: 6rpx;
  font-size: 22rpx;
  color: var(--muted);
  display: flex;
  flex-wrap: wrap;
  align-items: center;
}

.option {
  margin-left: 8rpx;
}

.stars {
  margin-left: 12rpx;
  color: var(--accent);
  font-size: 20rpx;
}

.note {
  display: block;
  margin-top: 8rpx;
  font-size: 23rpx;
  color: var(--muted);
}

.del {
  width: 52rpx;
  height: 52rpx;
  border-radius: 2rpx;
  border: 1rpx solid var(--line);
  background: transparent;
  color: var(--muted);
  font-size: 21rpx;
  display: flex;
  align-items: center;
  justify-content: center;
  align-self: center;
}
</style>
