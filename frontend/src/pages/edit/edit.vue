<script setup>
import { ref, computed } from 'vue'
import { onLoad } from '@dcloudio/uni-app'
import { catalogApi, mealApi } from '@/api'
import { pageBackground } from '@/theme'

const MEAL_TYPES = [
  { value: 1, label: '早餐' },
  { value: 2, label: '午餐' },
  { value: 3, label: '晚餐' },
  { value: 4, label: '加餐' }
]

const id = ref(null)
const loading = ref(true)
const saving = ref(false)
const bgStyle = computed(() => pageBackground())

const mealType = ref(guessMealType())
const merchants = ref([])
const foods = ref([])
const foodDetail = ref(null)
const merchantIndex = ref(-1)
const foodIndex = ref(-1)
const optionIds = ref([])
const amount = ref('')
const amountTouched = ref(false)
const rating = ref(0)
const note = ref('')
const today = new Date()
const date = ref(localDate(today))
const time = ref(`${String(today.getHours()).padStart(2, '0')}:${String(today.getMinutes()).padStart(2, '0')}`)
const manual = ref(false)
const manualMerchant = ref('')
const manualFood = ref('')
const clientToken = ref(randomToken())

const merchantNames = computed(() => merchants.value.map((m) => `${m.name} · ${m.location || ''}`))
const foodNames = computed(() => foods.value.map((f) => `${f.name}（￥${Number(f.basePrice).toFixed(0)}）`))
const selectedFood = computed(() => {
  if (foodIndex.value >= 0 && foods.value[foodIndex.value]) return foods.value[foodIndex.value]
  return foodDetail.value
})
const foodDisplay = computed(() => {
  if (foodIndex.value >= 0 && foodNames.value[foodIndex.value]) return foodNames.value[foodIndex.value]
  const food = selectedFood.value
  if (food) return `${food.name}（￥${Number(food.basePrice).toFixed(0)}）`
  return '这个餐次还没有菜品'
})
const options = computed(() => (foodDetail.value ? foodDetail.value.options : []))

function guessMealType() {
  const hour = new Date().getHours()
  if (hour < 10) return 1
  if (hour < 15) return 2
  if (hour < 21) return 3
  return 4
}

function localDate(d) {
  const y = d.getFullYear()
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${y}-${m}-${day}`
}

function randomToken() {
  return 'm' + Date.now().toString(36) + Math.random().toString(36).slice(2, 8)
}

onLoad(async (query) => {
  if (query && query.id) id.value = Number(query.id)
  const passedMeal = Number(query && query.mealType)
  if (passedMeal >= 1 && passedMeal <= 4) mealType.value = passedMeal
  await loadBase()
  if (id.value) {
    await loadRecord(id.value)
  } else if (query && query.foodId) {
    const food = await catalogApi.food(Number(query.foodId))
    selectFood(food)
    const index = merchants.value.findIndex((m) => m.id === food.merchantId)
    merchantIndex.value = index
    await loadFoods()
    ensureFoodSelected(food)
  }
  loading.value = false
})

/** 推荐卡片可能来自别的餐次：当前列表里没有时补进来，保证显示与保存都用这张卡。 */
function ensureFoodSelected(food) {
  let index = foods.value.findIndex((f) => f.id === food.id)
  if (index < 0) {
    foods.value.push({ ...food })
    index = foods.value.length - 1
  }
  foodIndex.value = index
}

async function loadBase() {
  merchants.value = await catalogApi.merchants()
  if (merchantIndex.value < 0 && merchants.value.length) {
    merchantIndex.value = 0
  }
  await loadFoods()
}

async function loadFoods() {
  const merchant = merchants.value[merchantIndex.value]
  if (!merchant) {
    foods.value = []
    return
  }
  foods.value = await catalogApi.foods({ merchantId: merchant.id, mealType: mealType.value })
  if (foodIndex.value >= 0 && !foods.value[foodIndex.value]) {
    foodIndex.value = -1
  }
}

async function onMerchantChange(e) {
  merchantIndex.value = Number(e.detail.value)
  foodIndex.value = -1
  foodDetail.value = null
  optionIds.value = []
  if (!amountTouched.value) amount.value = ''
  await loadFoods()
}

async function onFoodChange(e) {
  foodIndex.value = Number(e.detail.value)
  const food = foods.value[foodIndex.value]
  if (food) {
    const detail = await catalogApi.food(food.id)
    selectFood(detail)
  }
}

function selectFood(food) {
  foodDetail.value = food
  optionIds.value = []
  if (!amountTouched.value) {
    amount.value = String(food.basePrice)
  }
}

function toggleOption(option) {
  const index = optionIds.value.indexOf(option.id)
  if (index >= 0) {
    optionIds.value.splice(index, 1)
  } else {
    optionIds.value.push(option.id)
  }
  if (!amountTouched.value && foodDetail.value) {
    const delta = options.value
      .filter((o) => optionIds.value.includes(o.id))
      .reduce((sum, o) => sum + Number(o.priceDelta || 0), 0)
    amount.value = (Number(foodDetail.value.basePrice) + delta).toFixed(2)
  }
}

function selectMealType(value) {
  if (value === mealType.value) return
  mealType.value = value
  foodIndex.value = -1
  foodDetail.value = null
  optionIds.value = []
  if (!amountTouched.value) amount.value = ''
  loadFoods()
}

async function loadRecord(recordId) {
  const record = await mealApi.detail(recordId)
  mealType.value = record.mealType
  rating.value = record.rating || 0
  note.value = record.note || ''
  amount.value = String(record.amount)
  amountTouched.value = true
  if (record.eatenAt) {
    date.value = record.eatenAt.slice(0, 10)
    time.value = record.eatenAt.slice(11, 16)
  }
  if (record.foodId) {
    const food = await catalogApi.food(record.foodId)
    const index = merchants.value.findIndex((m) => m.id === food.merchantId)
    merchantIndex.value = index
    await loadFoods()
    ensureFoodSelected(food)
    foodDetail.value = food
    const names = (record.optionSummary || '').split(' + ').filter(Boolean)
    optionIds.value = (food.options || [])
      .filter((o) => names.includes(o.name))
      .map((o) => o.id)
  } else {
    manual.value = true
    manualMerchant.value = record.merchantName
    manualFood.value = record.foodName
  }
}

async function save() {
  if (saving.value) return
  const payload = {
    mealType: mealType.value,
    amount: amount.value === '' ? null : Number(amount.value),
    rating: rating.value || null,
    note: note.value || null,
    eatenAt: `${date.value}T${time.value}:00`
  }
  if (manual.value) {
    if (!manualMerchant.value.trim() || !manualFood.value.trim()) {
      uni.showToast({ title: '手填需要商户名和菜品名', icon: 'none' })
      return
    }
    payload.merchantName = manualMerchant.value.trim()
    payload.foodName = manualFood.value.trim()
  } else {
    if (!selectedFood.value) {
      uni.showToast({ title: '先选一个菜品', icon: 'none' })
      return
    }
    payload.foodId = selectedFood.value.id
    payload.optionIds = optionIds.value
  }
  saving.value = true
  try {
    if (id.value) {
      await mealApi.update(id.value, payload)
    } else {
      payload.clientToken = clientToken.value
      await mealApi.create(payload)
    }
    uni.showToast({ title: '已记录', icon: 'success' })
    setTimeout(() => uni.navigateBack(), 500)
  } finally {
    saving.value = false
  }
}
</script>

<template>
  <view class="screen" :style="bgStyle">
    <view class="page">
      <view class="meal-types">
        <view
          v-for="item in MEAL_TYPES"
          :key="item.value"
          class="chip"
          :class="{ active: mealType === item.value }"
          @tap="selectMealType(item.value)"
        >{{ item.label }}</view>
      </view>

      <view class="card">
        <view class="between">
          <text class="title">吃了什么</text>
          <view class="manual-switch" @tap="manual = !manual">
            <text :class="{ on: manual }">{{ manual ? '手填模式' : '从食品库选' }}</text>
          </view>
        </view>

        <template v-if="!manual">
          <text class="label">商户</text>
          <picker :range="merchantNames" :value="merchantIndex < 0 ? 0 : merchantIndex" @change="onMerchantChange">
            <view class="input picker">
              {{ merchantNames[merchantIndex] || '暂无可选商户，去食品库添加' }}
            </view>
          </picker>

          <text class="label">菜品</text>
          <picker :range="foodNames" :value="foodIndex < 0 ? 0 : foodIndex" @change="onFoodChange">
            <view class="input picker">
              {{ foodDisplay }}
            </view>
          </picker>

          <template v-if="options.length">
            <text class="label">口味 / 组合（可多选）</text>
            <view class="options">
              <view
                v-for="option in options"
                :key="option.id"
                class="chip"
                :class="{ active: optionIds.includes(option.id) }"
                @tap="toggleOption(option)"
              >
                {{ option.name }}<text v-if="Number(option.priceDelta) > 0"> +{{ Number(option.priceDelta).toFixed(0) }}</text>
              </view>
            </view>
          </template>

          <view v-if="selectedFood" class="food-hint">
            <text>{{ selectedFood.kind === 'COMBO' ? '套餐' : '单品' }}</text>
            <text v-if="selectedFood.tags"> · {{ selectedFood.tags }}</text>
            <text v-if="selectedFood.description"> · {{ selectedFood.description }}</text>
          </view>
        </template>

        <template v-else>
          <text class="label">商户名</text>
          <input v-model="manualMerchant" class="input" placeholder="例如：楼下小馆" />
          <text class="label">菜品名</text>
          <input v-model="manualFood" class="input" placeholder="例如：牛肉面" />
        </template>
      </view>

      <view class="card">
        <view class="row between">
          <text class="title">金额</text>
          <view class="amount-edit">
            <text class="yuan">￥</text>
            <input v-model="amount" class="amount-input" type="digit" placeholder="0.00" @input="amountTouched = true" />
          </view>
        </view>

        <text class="label">用餐时间</text>
        <view class="row gap">
          <picker mode="date" :value="date" @change="date = $event.detail.value">
            <view class="input picker flex1">{{ date }}</view>
          </picker>
          <picker mode="time" :value="time" @change="time = $event.detail.value">
            <view class="input picker time-picker">{{ time }}</view>
          </picker>
        </view>

        <text class="label">体验评分（可选）</text>
        <view class="stars">
          <text
            v-for="n in 5"
            :key="n"
            class="star"
            :class="{ lit: n <= rating }"
            @tap="rating = rating === n ? 0 : n"
          >★</text>
        </view>

        <text class="label">备注（可选）</text>
        <textarea v-model="note" class="input textarea" maxlength="200" placeholder="分量、口味、排队情况…" />
      </view>

      <button class="btn primary save" :disabled="saving || loading" @tap="save">
        {{ saving ? '保存中…' : (id ? '保存修改' : '记下这一餐') }}
      </button>
    </view>
  </view>
</template>

<style scoped>
.meal-types {
  display: flex;
  flex-wrap: wrap;
  margin-bottom: 10rpx;
}

.card {
  margin-bottom: 22rpx;
}

.manual-switch {
  font-size: 22rpx;
  color: var(--muted);
  padding: 2rpx 0;
  border-bottom: 1rpx solid var(--line);
}

.manual-switch .on {
  color: var(--primary);
  font-weight: 600;
  border-bottom: 1rpx solid var(--primary);
}

.picker {
  display: flex;
  align-items: center;
  color: var(--text);
}

.flex1 {
  flex: 1;
}

.time-picker {
  width: 220rpx;
  text-align: center;
}

.options {
  display: flex;
  flex-wrap: wrap;
  margin-top: 4rpx;
}

.food-hint {
  margin-top: 18rpx;
  font-size: 23rpx;
  color: var(--muted);
  line-height: 1.5;
}

.amount-edit {
  display: flex;
  align-items: baseline;
}

.yuan {
  font-family: 'Songti SC', 'STSong', 'Noto Serif SC', serif;
  color: var(--primary);
  font-size: 28rpx;
  font-weight: 600;
}

.amount-input {
  width: 180rpx;
  text-align: right;
  font-family: 'Songti SC', 'STSong', 'Noto Serif SC', serif;
  font-size: 42rpx;
  font-weight: 600;
  color: var(--text);
}

.gap {
  gap: 20rpx;
}

.stars {
  display: flex;
  gap: 14rpx;
  padding: 6rpx 0;
}

.star {
  font-size: 48rpx;
  color: var(--line);
  line-height: 1;
}

.star.lit {
  color: var(--accent);
}

.textarea {
  height: 150rpx;
  padding-top: 18rpx;
}

.save {
  margin-top: 10rpx;
}
</style>
