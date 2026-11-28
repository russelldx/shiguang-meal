<script setup>
import { ref, computed } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { catalogApi } from '@/api'
import { pageBackground } from '@/theme'

const TABS = [
  { id: 'foods', label: '菜品' },
  { id: 'merchants', label: '商户' },
  { id: 'dicts', label: '字典' }
]
const MEAL_TYPES = [
  { value: 1, label: '早' },
  { value: 2, label: '午' },
  { value: 3, label: '晚' },
  { value: 4, label: '加' }
]
const MERCHANT_TYPES = [
  { value: 'CANTEEN', label: '食堂' },
  { value: 'DINE_IN', label: '堂食' },
  { value: 'TAKEOUT', label: '外卖' },
  { value: 'SHOP', label: '小店' }
]
const DICT_KINDS = [
  { value: 'TAG', label: '标签' },
  { value: 'FLAVOR', label: '口味' },
  { value: 'COMBO_TYPE', label: '套餐组合' }
]

const tab = ref('foods')
const foods = ref([])
const merchants = ref([])
const dicts = ref([])
const loading = ref(false)
const bgStyle = computed(() => pageBackground())

const mealTypeFilter = ref(0)
const kindFilter = ref('')
const keyword = ref('')
const dictKind = ref('TAG')

const showFoodForm = ref(false)
const editingFood = ref(null)
const foodForm = ref(emptyFood())
const showMerchantForm = ref(false)
const editingMerchant = ref(null)
const merchantForm = ref({ name: '', type: 'CANTEEN', location: '', note: '' })
const showDictForm = ref(false)
const dictForm = ref({ kind: 'TAG', label: '' })
const saving = ref(false)

const dictPlaceholder = computed(() => {
  if (dictForm.value.kind === 'COMBO_TYPE') return '例如 主食+饮料'
  if (dictForm.value.kind === 'FLAVOR') return '例如 微辣'
  return '例如 下饭'
})

function optionPlaceholder(option) {
  return option.kind === 'COMPONENT' ? '例如 主食+饮料' : '例如 微辣'
}

const merchantNames = computed(() => merchants.value.map((m) => `${m.name}${m.location ? ' · ' + m.location : ''}`))
const merchantIndex = ref(-1)

function emptyFood() {
  return {
    name: '',
    kind: 'SINGLE',
    mealTypes: [2, 3],
    basePrice: '',
    tags: '',
    description: '',
    options: []
  }
}

function typeLabel(value) {
  const item = MERCHANT_TYPES.find((t) => t.value === value)
  return item ? item.label : value
}

function dictKindLabel(value) {
  const item = DICT_KINDS.find((t) => t.value === value)
  return item ? item.label : value
}

function mealTypeText(types) {
  return (types || []).map((value) => {
    const item = MEAL_TYPES.find((m) => m.value === value)
    return item ? item.label : ''
  }).join(' ')
}

function tagsOf(tags) {
  return (tags || '').split(',').map((s) => s.trim()).filter(Boolean)
}

async function loadFoods() {
  loading.value = true
  try {
    const params = {}
    if (mealTypeFilter.value) params.mealType = mealTypeFilter.value
    if (kindFilter.value) params.kind = kindFilter.value
    if (keyword.value.trim()) params.keyword = keyword.value.trim()
    foods.value = await catalogApi.foods(params)
  } finally {
    loading.value = false
  }
}

async function loadMerchants() {
  merchants.value = await catalogApi.merchants()
}

async function loadDicts() {
  dicts.value = await catalogApi.dicts(dictKind.value)
}

function switchTab(id) {
  tab.value = id
  if (id === 'foods') loadFoods()
  if (id === 'merchants') loadMerchants()
  if (id === 'dicts') loadDicts()
}

function selectMealType(value) {
  mealTypeFilter.value = value
  loadFoods()
}

function selectKind(value) {
  kindFilter.value = value
  loadFoods()
}

function search() {
  loadFoods()
}

function selectDictKind(value) {
  dictKind.value = value
  loadDicts()
}

function openFood(item) {
  if (!item) {
    editingFood.value = null
    foodForm.value = emptyFood()
    merchantIndex.value = merchants.value.length ? 0 : -1
    showFoodForm.value = true
    return
  }
  const actions = ['记这一餐']
  if (item.owner) {
    actions.push('编辑菜品', '删除菜品')
  }
  uni.showActionSheet({
    itemList: actions,
    success: async (res) => {
      if (res.tapIndex === 0) {
        uni.navigateTo({ url: `/pages/edit/edit?foodId=${item.id}` })
      } else if (res.tapIndex === 1) {
        await startEditFood(item)
      } else if (res.tapIndex === 2) {
        removeFood(item)
      }
    }
  })
}

async function startEditFood(item) {
  if (!merchants.value.length) await loadMerchants()
  merchantIndex.value = merchants.value.findIndex((m) => m.id === item.merchantId)
  if (merchantIndex.value < 0 && merchants.value.length) merchantIndex.value = 0
  editingFood.value = item
  foodForm.value = {
    name: item.name,
    kind: item.kind,
    mealTypes: [...(item.mealTypes || [])],
    basePrice: String(item.basePrice),
    tags: item.tags || '',
    description: item.description || '',
    options: (item.options || []).map((o) => ({
      kind: o.kind,
      name: o.name,
      priceDelta: String(o.priceDelta || 0)
    }))
  }
  showFoodForm.value = true
}

function toggleMealType(value) {
  const list = foodForm.value.mealTypes
  const index = list.indexOf(value)
  if (index >= 0) {
    list.splice(index, 1)
  } else {
    list.push(value)
  }
}

function addOption() {
  foodForm.value.options.push({ kind: 'FLAVOR', name: '', priceDelta: '' })
}

function removeOption(index) {
  foodForm.value.options.splice(index, 1)
}

function onKindChange(value) {
  foodForm.value.kind = value
}

async function saveFood() {
  if (saving.value) return
  const form = foodForm.value
  if (!form.name.trim()) {
    uni.showToast({ title: '请填写菜品名', icon: 'none' })
    return
  }
  if (!form.mealTypes.length) {
    uni.showToast({ title: '至少选择一个餐次', icon: 'none' })
    return
  }
  const price = Number(form.basePrice)
  if (form.basePrice === '' || Number.isNaN(price) || price < 0) {
    uni.showToast({ title: '请填写不小于 0 的价格', icon: 'none' })
    return
  }
  const merchant = merchants.value[merchantIndex.value]
  if (!merchant) {
    uni.showToast({ title: '请先添加商户', icon: 'none' })
    return
  }
  for (const option of form.options) {
    if (!option.name.trim()) {
      uni.showToast({ title: '选项名不能为空', icon: 'none' })
      return
    }
  }
  saving.value = true
  try {
    const payload = {
      merchantId: merchant.id,
      name: form.name.trim(),
      kind: form.kind,
      mealTypes: [...form.mealTypes].sort(),
      basePrice: price,
      tags: form.tags.trim() || null,
      description: form.description.trim() || null,
      options: form.options.map((o, index) => ({
        kind: o.kind,
        name: o.name.trim(),
        priceDelta: Number(o.priceDelta) || 0,
        sortNo: index
      }))
    }
    if (editingFood.value) {
      await catalogApi.updateFood(editingFood.value.id, payload)
    } else {
      await catalogApi.createFood(payload)
    }
    showFoodForm.value = false
    uni.showToast({ title: '已保存', icon: 'none' })
    await loadFoods()
  } finally {
    saving.value = false
  }
}

async function removeFood(item) {
  uni.showModal({
    title: '删除菜品',
    content: `确定删除「${item.name}」？历史记录不会受影响。`,
    confirmColor: '#A9542F',
    success: async (res) => {
      if (!res.confirm) return
      await catalogApi.deleteFood(item.id)
      uni.showToast({ title: '已删除', icon: 'none' })
      loadFoods()
    }
  })
}

function openMerchant(item) {
  if (item && !item.owner) {
    uni.showToast({ title: '系统预置商户，不能修改', icon: 'none' })
    return
  }
  editingMerchant.value = item || null
  if (item) {
    merchantForm.value = {
      name: item.name,
      type: item.type,
      location: item.location || '',
      note: item.note || ''
    }
  } else {
    merchantForm.value = { name: '', type: 'CANTEEN', location: '', note: '' }
  }
  showMerchantForm.value = true
}

function onMerchantTypeChange(e) {
  const index = Number(e.detail.value)
  merchantForm.value.type = MERCHANT_TYPES[index] ? MERCHANT_TYPES[index].value : 'CANTEEN'
}

async function saveMerchant() {
  if (saving.value) return
  const form = merchantForm.value
  if (!form.name.trim()) {
    uni.showToast({ title: '请填写商户名', icon: 'none' })
    return
  }
  saving.value = true
  try {
    const payload = {
      name: form.name.trim(),
      type: form.type,
      location: form.location.trim() || null,
      note: form.note.trim() || null
    }
    if (editingMerchant.value) {
      await catalogApi.updateMerchant(editingMerchant.value.id, payload)
    } else {
      await catalogApi.createMerchant(payload)
    }
    showMerchantForm.value = false
    uni.showToast({ title: '已保存', icon: 'none' })
    await loadMerchants()
  } finally {
    saving.value = false
  }
}

function merchantTypeIndex() {
  const index = MERCHANT_TYPES.findIndex((t) => t.value === merchantForm.value.type)
  return index < 0 ? 0 : index
}

async function removeMerchant(item) {
  uni.showModal({
    title: '删除商户',
    content: `确定删除「${item.name}」？如果下面还有菜品需要先处理。`,
    confirmColor: '#A9542F',
    success: async (res) => {
      if (!res.confirm) return
      await catalogApi.deleteMerchant(item.id)
      uni.showToast({ title: '已删除', icon: 'none' })
      loadMerchants()
    }
  })
}

function openDict() {
  dictForm.value = { kind: dictKind.value, label: '' }
  showDictForm.value = true
}

function onDictKindChange(e) {
  const index = Number(e.detail.value)
  dictForm.value.kind = DICT_KINDS[index] ? DICT_KINDS[index].value : 'TAG'
}

async function saveDict() {
  if (saving.value) return
  if (!dictForm.value.label.trim()) {
    uni.showToast({ title: '请填写字典值', icon: 'none' })
    return
  }
  saving.value = true
  try {
    await catalogApi.createDict({
      kind: dictForm.value.kind,
      label: dictForm.value.label.trim()
    })
    showDictForm.value = false
    uni.showToast({ title: '已添加', icon: 'none' })
    await loadDicts()
  } finally {
    saving.value = false
  }
}

function removeDict(item) {
  if (!item.owner) {
    uni.showToast({ title: '系统字典不可删除', icon: 'none' })
    return
  }
  uni.showModal({
    title: '删除字典项',
    content: `确定删除「${item.label}」？`,
    confirmColor: '#A9542F',
    success: async (res) => {
      if (!res.confirm) return
      await catalogApi.deleteDict(item.id)
      uni.showToast({ title: '已删除', icon: 'none' })
      loadDicts()
    }
  })
}

function addFood() {
  if (!merchants.value.length) {
    loadMerchants()
  }
  openFood(null)
}

function closeFoodForm() {
  showFoodForm.value = false
}

function closeMerchantForm() {
  showMerchantForm.value = false
}

function closeDictForm() {
  showDictForm.value = false
}

onShow(async () => {
  await loadMerchants()
  if (tab.value === 'foods') await loadFoods()
  if (tab.value === 'dicts') await loadDicts()
})
</script>

<template>
  <view class="screen" :style="bgStyle">
    <view class="page">
      <view class="tabs">
        <view
          v-for="item in TABS"
          :key="item.id"
          class="tab"
          :class="{ active: tab === item.id }"
          @tap="switchTab(item.id)"
        >{{ item.label }}</view>
      </view>

      <template v-if="tab === 'foods'">
        <view class="search">
          <input
            v-model="keyword"
            class="search-input"
            placeholder="搜菜品名或标签"
            confirm-type="search"
            @confirm="search"
          />
          <text class="search-btn" @tap="search">搜索</text>
        </view>
        <view class="filters">
          <view
            v-for="item in [{ value: 0, label: '全部' }, ...MEAL_TYPES]"
            :key="'m' + item.value"
            class="chip"
            :class="{ active: mealTypeFilter === item.value }"
            @tap="selectMealType(item.value)"
          >{{ item.label }}</view>
          <view class="filter-gap" />
          <view
            class="chip"
            :class="{ active: kindFilter === 'COMBO' }"
            @tap="selectKind(kindFilter === 'COMBO' ? '' : 'COMBO')"
          >套餐</view>
          <view
            class="chip"
            :class="{ active: kindFilter === 'SINGLE' }"
            @tap="selectKind(kindFilter === 'SINGLE' ? '' : 'SINGLE')"
          >单品</view>
        </view>

        <view v-if="!loading && !foods.length" class="card">
          <view class="empty">
            <text>没有找到菜品，换个条件或自己加一个</text>
          </view>
        </view>

        <view v-if="foods.length" class="card list-card">
          <view v-for="item in foods" :key="item.id" class="food-row" @tap="openFood(item)">
            <view class="food-head">
              <text class="food-name">{{ item.name }}</text>
              <view class="row chips-inline">
                <text v-if="item.owner" class="owner">我的</text>
                <text class="kind">{{ item.kind === 'COMBO' ? '套餐' : '单品' }}</text>
              </view>
            </view>
            <text class="muted food-merchant">{{ item.merchantName }} · {{ mealTypeText(item.mealTypes) }}</text>
            <view class="row between food-foot">
              <view class="tags">
                <text v-for="tag in tagsOf(item.tags)" :key="tag" class="tag">{{ tag }}</text>
              </view>
              <text class="price">￥{{ Number(item.basePrice).toFixed(0) }}</text>
            </view>
            <text v-if="item.options && item.options.length" class="muted options">
              可选：{{ item.options.map((o) => o.name).join(' / ') }}
            </text>
          </view>
        </view>

        <view class="fab" @tap="addFood"><text>+</text></view>
      </template>

      <template v-if="tab === 'merchants'">
        <view v-if="merchants.length" class="card list-card">
          <view v-for="item in merchants" :key="item.id" class="merchant-row" @tap="openMerchant(item)">
            <view class="between">
              <view class="col">
                <text class="merchant-name">{{ item.name }}</text>
                <text class="muted">{{ typeLabel(item.type) }}{{ item.location ? ' · ' + item.location : '' }}</text>
              </view>
              <view class="row chips-inline">
                <text v-if="item.owner" class="owner">我的</text>
                <text class="arrow">›</text>
              </view>
            </view>
            <text v-if="item.note" class="muted note">{{ item.note }}</text>
            <text v-if="item.owner" class="del-link" @tap.stop="removeMerchant(item)">删除</text>
          </view>
        </view>
        <view v-if="!merchants.length" class="card">
          <view class="empty"><text>还没有商户，先加一个常去的地方</text></view>
        </view>
        <view class="fab" @tap="openMerchant(null)"><text>+</text></view>
      </template>

      <template v-if="tab === 'dicts'">
        <view class="filters">
          <view
            v-for="item in DICT_KINDS"
            :key="item.value"
            class="chip"
            :class="{ active: dictKind === item.value }"
            @tap="selectDictKind(item.value)"
          >{{ item.label }}</view>
        </view>
        <view class="card dict-card">
          <view v-for="item in dicts" :key="item.id" class="dict-row">
            <view class="row">
              <text class="dict-label">{{ item.label }}</text>
              <text v-if="item.owner" class="owner">我的</text>
              <text v-else class="system">系统</text>
            </view>
            <text v-if="item.owner" class="del-link" @tap="removeDict(item)">删除</text>
          </view>
          <view v-if="!dicts.length" class="empty"><text>这个分类还没有字典项</text></view>
        </view>
        <button class="btn ghost dict-add" @tap="openDict">添加{{ dictKindLabel(dictKind) }}</button>
      </template>
    </view>

    <view v-if="showFoodForm" class="sheet-mask" @tap="closeFoodForm">
      <view class="sheet" @tap.stop>
        <view class="sheet-head">
          <text class="sheet-title">{{ editingFood ? '编辑菜品' : '新增菜品' }}</text>
          <text class="sheet-close" @tap="closeFoodForm">关闭</text>
        </view>
        <scroll-view scroll-y class="sheet-scroll">
          <text class="label">商户</text>
          <picker :range="merchantNames" :value="merchantIndex < 0 ? 0 : merchantIndex" @change="merchantIndex = Number($event.detail.value)">
            <view class="input picker-box">{{ merchantNames[merchantIndex] || '请选择商户' }}</view>
          </picker>

          <text class="label">菜品名</text>
          <input v-model="foodForm.name" class="input" placeholder="例如 番茄炒蛋盖饭" />

          <text class="label">类型</text>
          <view class="row gap">
            <view class="chip" :class="{ active: foodForm.kind === 'SINGLE' }" @tap="onKindChange('SINGLE')">单品</view>
            <view class="chip" :class="{ active: foodForm.kind === 'COMBO' }" @tap="onKindChange('COMBO')">套餐</view>
          </view>

          <text class="label">适合餐次</text>
          <view class="row gap">
            <view
              v-for="item in MEAL_TYPES"
              :key="item.value"
              class="chip"
              :class="{ active: foodForm.mealTypes.includes(item.value) }"
              @tap="toggleMealType(item.value)"
            >{{ item.label }}</view>
          </view>

          <view class="row gap">
            <view class="field half">
              <text class="label">基础价（元）</text>
              <input v-model="foodForm.basePrice" class="input" type="digit" placeholder="0.00" />
            </view>
            <view class="field half">
              <text class="label">标签（逗号分隔）</text>
              <input v-model="foodForm.tags" class="input" placeholder="辣, 下饭" />
            </view>
          </view>

          <text class="label">描述</text>
          <input v-model="foodForm.description" class="input" placeholder="一句话记住它" />

          <view class="between options-head">
            <text class="label">口味 / 组合（可选）</text>
            <text class="add-option" @tap="addOption">+ 添加</text>
          </view>
          <view v-for="(option, index) in foodForm.options" :key="index" class="option-row">
            <picker
              :range="['口味', '组合']"
              :value="option.kind === 'COMPONENT' ? 1 : 0"
              @change="option.kind = Number($event.detail.value) === 1 ? 'COMPONENT' : 'FLAVOR'"
            >
              <view class="option-kind">{{ option.kind === 'COMPONENT' ? '组合' : '口味' }}</view>
            </picker>
            <input v-model="option.name" class="input option-name" :placeholder="optionPlaceholder(option)" />
            <input v-model="option.priceDelta" class="input option-price" type="digit" placeholder="加价" />
            <text class="option-del" @tap="removeOption(index)">×</text>
          </view>

          <button class="btn primary save" :disabled="saving" @tap="saveFood">
            {{ saving ? '保存中…' : '保存菜品' }}
          </button>
        </scroll-view>
      </view>
    </view>

    <view v-if="showMerchantForm" class="sheet-mask" @tap="closeMerchantForm">
      <view class="sheet" @tap.stop>
        <view class="sheet-head">
          <text class="sheet-title">{{ editingMerchant ? '编辑商户' : '新增商户' }}</text>
          <text class="sheet-close" @tap="closeMerchantForm">关闭</text>
        </view>
        <text class="label">商户名</text>
        <input v-model="merchantForm.name" class="input" placeholder="例如 一食堂二楼" />
        <text class="label">类型</text>
        <picker :range="MERCHANT_TYPES.map((t) => t.label)" :value="merchantTypeIndex()" @change="onMerchantTypeChange">
          <view class="input picker-box">{{ typeLabel(merchantForm.type) }}</view>
        </picker>
        <text class="label">地点</text>
        <input v-model="merchantForm.location" class="input" placeholder="例如 东区教学楼旁" />
        <text class="label">备注</text>
        <input v-model="merchantForm.note" class="input" placeholder="营业时间、招牌菜等" />
        <button class="btn primary save" :disabled="saving" @tap="saveMerchant">
          {{ saving ? '保存中…' : '保存商户' }}
        </button>
      </view>
    </view>

    <view v-if="showDictForm" class="sheet-mask" @tap="closeDictForm">
      <view class="sheet" @tap.stop>
        <view class="sheet-head">
          <text class="sheet-title">添加字典项</text>
          <text class="sheet-close" @tap="closeDictForm">关闭</text>
        </view>
        <text class="label">分类</text>
        <picker :range="DICT_KINDS.map((t) => t.label)" :value="DICT_KINDS.findIndex((t) => t.value === dictForm.kind)" @change="onDictKindChange">
          <view class="input picker-box">{{ dictKindLabel(dictForm.kind) }}</view>
        </picker>
        <text class="label">字典值</text>
        <input v-model="dictForm.label" class="input" :placeholder="dictPlaceholder" />
        <button class="btn primary save" :disabled="saving" @tap="saveDict">
          {{ saving ? '保存中…' : '保存' }}
        </button>
      </view>
    </view>
  </view>
</template>

<style scoped>
.tabs {
  display: flex;
  border-bottom: 1rpx solid var(--line);
  margin-bottom: 22rpx;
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

.search {
  display: flex;
  align-items: center;
  gap: 18rpx;
  padding: 16rpx 0;
  border-bottom: 1rpx solid var(--line);
  margin-bottom: 18rpx;
}

.search-input {
  flex: 1;
  font-size: 27rpx;
  color: var(--text);
}

.search-btn {
  font-size: 23rpx;
  color: var(--primary);
  padding: 4rpx 0;
  border-bottom: 1rpx solid var(--primary);
  letter-spacing: 1rpx;
}

.filters {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
}

.filter-gap {
  width: 18rpx;
}

.list-card {
  padding: 0 28rpx;
}

.food-row {
  padding: 24rpx 0;
  border-bottom: 1rpx solid var(--line);
}

.food-row:last-child,
.merchant-row:last-child {
  border-bottom: none;
}

.food-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.food-name {
  font-size: 29rpx;
  font-weight: 600;
}

.chips-inline {
  gap: 10rpx;
}

.owner,
.kind,
.system {
  display: inline-block;
  padding: 3rpx 10rpx;
  border: 1rpx solid var(--line);
  border-radius: 2rpx;
  background: transparent;
  color: var(--muted);
  font-size: 19rpx;
  letter-spacing: 1rpx;
}

.owner {
  color: var(--primary);
  border-color: var(--primary);
}

.food-merchant {
  display: block;
  margin-top: 8rpx;
}

.food-foot {
  margin-top: 14rpx;
}

.tags {
  display: flex;
  flex-wrap: wrap;
}

.price {
  font-family: 'Songti SC', 'STSong', 'Noto Serif SC', serif;
  font-size: 27rpx;
  font-weight: 600;
  color: var(--primary);
}

.options {
  display: block;
  margin-top: 10rpx;
  font-size: 22rpx;
}

.merchant-row {
  padding: 24rpx 0;
  border-bottom: 1rpx solid var(--line);
}

.merchant-name {
  font-size: 28rpx;
  font-weight: 600;
  margin-bottom: 6rpx;
}

.arrow {
  color: var(--muted);
  font-size: 34rpx;
}

.note {
  display: block;
  margin-top: 10rpx;
}

.del-link {
  display: inline-block;
  margin-top: 10rpx;
  font-size: 22rpx;
  color: #a1432b;
}

.dict-card {
  padding: 8rpx 28rpx;
}

.dict-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 22rpx 0;
  border-bottom: 1rpx solid var(--line);
}

.dict-row:last-child {
  border-bottom: none;
}

.dict-label {
  font-size: 27rpx;
  font-weight: 600;
  margin-right: 12rpx;
}

.dict-add {
  margin-top: 24rpx;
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
  max-height: 86vh;
  background: var(--card-solid);
  border-radius: 0;
  border-top: 2rpx solid var(--text);
  padding: 30rpx 34rpx calc(34rpx + env(safe-area-inset-bottom));
  animation: sheetUp 0.28s ease;
}

@keyframes sheetUp {
  from { transform: translateY(60rpx); opacity: 0.4; }
  to { transform: translateY(0); opacity: 1; }
}

.sheet-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8rpx;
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

.sheet-scroll {
  max-height: 74vh;
}

.picker-box {
  color: var(--text);
}

.field.half {
  flex: 1;
}

.gap {
  gap: 16rpx;
  flex-wrap: wrap;
}

.options-head {
  margin-top: 12rpx;
}

.add-option {
  font-size: 24rpx;
  color: var(--primary);
  font-weight: 600;
  padding: 16rpx 0 8rpx;
}

.option-row {
  display: flex;
  align-items: center;
  gap: 12rpx;
  margin-bottom: 14rpx;
}

.option-kind {
  font-size: 22rpx;
  color: var(--primary);
  background: var(--primary-soft);
  padding: 16rpx 18rpx;
  border-radius: 2rpx;
  white-space: nowrap;
}

.option-name {
  flex: 1;
}

.option-price {
  width: 120rpx;
  text-align: center;
}

.option-del {
  color: var(--muted);
  font-size: 36rpx;
  padding: 0 6rpx;
}

.save {
  margin-top: 34rpx;
}
</style>
