<script setup>
import { ref, computed } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { authApi, settingApi, statsApi, agentApi } from '@/api'
import { getUser, setUser, clearToken } from '@/api/request'
import { pageBackground, themeState, PRESETS } from '@/theme'

const user = ref(getUser() || {})
const setting = ref(null)
const budget = ref('')
const province = ref('')
const city = ref('')
const contextLimit = ref('400')
const allowAdd = ref(true)
const allowUpdate = ref(false)
const allowDelete = ref(false)
const saving = ref(false)
const week = ref(null)
const routes = ref([])
const showRoutes = ref(false)
const bgStyle = computed(() => pageBackground())

const nickname = computed(() => user.value.nickname || '人间值得')
const initial = computed(() => (nickname.value || '食').slice(0, 1))
const username = computed(() => user.value.username || '')
const themeName = computed(() => {
  const preset = PRESETS.find((p) => p.id === themeState.preset)
  return preset ? preset.name : '暖阳'
})
const showWeekSpending = computed(() => (setting.value ? Number(setting.value.showWeekSpending) === 1 : true))
const weekText = computed(() => {
  if (!week.value || !week.value.overview) return ''
  return `本周 ${week.value.overview.mealCount} 餐 · ￥${Number(week.value.overview.amount).toFixed(2)}`
})

async function load() {
  try {
    user.value = await authApi.me()
    setUser(user.value)
  } catch (e) {
    // 使用本地缓存
  }
  try {
    setting.value = await settingApi.get()
    budget.value = setting.value.weeklyBudget === null || setting.value.weeklyBudget === undefined
      ? ''
      : String(setting.value.weeklyBudget)
    province.value = setting.value.province || '四川'
    city.value = setting.value.city || '成都'
    const chars = Number(setting.value.chatContextLimit) || 400000
    contextLimit.value = String(Math.round(chars / 100) / 10)
    allowAdd.value = setting.value.agentAllowAdd === undefined
      ? true : Number(setting.value.agentAllowAdd) === 1
    allowUpdate.value = setting.value.agentAllowUpdate === undefined
      ? false : Number(setting.value.agentAllowUpdate) === 1
    allowDelete.value = setting.value.agentAllowDelete === undefined
      ? false : Number(setting.value.agentAllowDelete) === 1
  } catch (e) {
    setting.value = null
  }
  try {
    week.value = await statsApi.stats({ preset: 'week' })
  } catch (e) {
    week.value = null
  }
}

async function toggleSpending(e) {  const value = e.detail.value ? 1 : 0
  try {
    const result = await settingApi.save({ showWeekSpending: value })
    setting.value = result
    uni.showToast({ title: value ? '首页会展示花费' : '已隐藏花费', icon: 'none' })
  } catch (e) {
    if (setting.value) {
      setting.value = { ...setting.value, showWeekSpending: value ? 0 : 1 }
    }
  }
}

function onAllowChange(key, e) {
  const value = e.detail.value
  if (key === 'add') allowAdd.value = value
  if (key === 'update') allowUpdate.value = value
  if (key === 'delete') allowDelete.value = value
}

async function saveSetting() {
  if (saving.value) return
  const value = Number(budget.value)
  if (budget.value !== '' && (Number.isNaN(value) || value < 0)) {
    uni.showToast({ title: '预算应为不小于 0 的数字', icon: 'none' })
    return
  }
  const limitK = Number(contextLimit.value)
  if (Number.isNaN(limitK) || limitK < 1 || limitK > 400) {
    uni.showToast({ title: '记忆上限应在 1～400 千字之间', icon: 'none' })
    return
  }
  saving.value = true
  try {
    setting.value = await settingApi.save({
      showWeekSpending: showWeekSpending.value ? 1 : 0,
      weeklyBudget: budget.value === '' ? 0 : value,
      province: province.value.trim() || '四川',
      city: city.value.trim() || '成都',
      chatContextLimit: Math.round(limitK * 1000),
      agentAllowAdd: allowAdd.value ? 1 : 0,
      agentAllowUpdate: allowUpdate.value ? 1 : 0,
      agentAllowDelete: allowDelete.value ? 1 : 0
    })
    uni.showToast({ title: '已保存', icon: 'none' })
  } finally {
    saving.value = false
  }
}

async function openRoutes() {
  showRoutes.value = true
  uni.hideTabBar({ animation: true })
  if (routes.value.length) return
  try {
    routes.value = await agentApi.routes()
  } catch (e) {
    routes.value = []
  }
}

function closeRoutes() {
  showRoutes.value = false
  uni.showTabBar({ animation: true })
}

function go(url) {
  uni.navigateTo({ url })
}

function logout() {
  uni.showModal({
    title: '退出登录',
    content: '记录会保留在账号里，下次登录还能看到。',
    confirmColor: '#A9542F',
    success: async (res) => {
      if (!res.confirm) return
      try {
        await authApi.logout()
      } catch (e) {
        // 即使接口失败也清理本地登录态
      }
      clearToken()
      uni.reLaunch({ url: '/pages/login/login' })
    }
  })
}

onShow(load)
</script>

<template>
  <view class="screen" :style="bgStyle">
    <view class="page">
      <view class="profile">
        <view class="avatar display">
          <text>{{ initial }}</text>
        </view>
        <view class="profile-body">
          <text class="nickname display">{{ nickname }}</text>
          <text class="handle">@{{ username }}</text>
          <text class="week-text">{{ weekText }}</text>
        </view>
        <view class="theme-badge" @tap="go('/pages/theme/theme')">
          <view class="dot" :style="{ background: themeState.primaryColor }" />
          <text>{{ themeName }}</text>
        </view>
      </view>

      <view class="section-title"><text>偏好设置</text></view>
      <view class="card settings">
        <view class="row between setting-row">
          <view class="col">
            <text class="setting-name">首页展示本周花费</text>
            <text class="muted">关掉后首页只显示餐数</text>
          </view>
          <switch
            :checked="showWeekSpending"
            :color="themeState.primaryColor"
            style="transform: scale(0.8)"
            @change="toggleSpending"
          />
        </view>

        <view class="divider" />

        <view class="field">
          <text class="label">周预算（元）</text>
          <input v-model="budget" class="input" type="digit" placeholder="例如 300，留空表示不设预算" />
        </view>
        <view class="row gap">
          <view class="field half">
            <text class="label">省份</text>
            <input v-model="province" class="input" placeholder="四川" />
          </view>
          <view class="field half">
            <text class="label">城市</text>
            <input v-model="city" class="input" placeholder="成都" />
          </view>
        </view>
        <text class="muted hint">天气按这里的城市查询，推荐时会参考冷热。</text>

        <view class="field">
          <text class="label">聊天记忆上限（千字）</text>
          <input v-model="contextLimit" class="input" type="digit" placeholder="默认 400" />
        </view>
        <text class="muted hint">聊天会记住最近这些字；超出后自动压缩更早的对话，默认 400 千字。</text>

        <view class="divider" />

        <text class="label">AI 写权限</text>
        <view class="row between setting-row">
          <view class="col">
            <text class="setting-name">新增菜品与商户</text>
            <text class="muted">默认开启，AI 可按你的要求加菜</text>
          </view>
          <switch
            :checked="allowAdd"
            :color="themeState.primaryColor"
            style="transform: scale(0.8)"
            @change="onAllowChange('add', $event)"
          />
        </view>
        <view class="row between setting-row">
          <view class="col">
            <text class="setting-name">修改菜品与商户</text>
            <text class="muted">默认关闭，打开后才能改价、改名</text>
          </view>
          <switch
            :checked="allowUpdate"
            :color="themeState.primaryColor"
            style="transform: scale(0.8)"
            @change="onAllowChange('update', $event)"
          />
        </view>
        <view class="row between setting-row">
          <view class="col">
            <text class="setting-name">删除菜品与商户</text>
            <text class="muted">默认关闭，打开后才能删自己加的数据</text>
          </view>
          <switch
            :checked="allowDelete"
            :color="themeState.primaryColor"
            style="transform: scale(0.8)"
            @change="onAllowChange('delete', $event)"
          />
        </view>
        <text class="muted hint">系统预置的菜品和商户始终不能改删；改完点下面保存设置生效。</text>

        <button class="btn primary save" :disabled="saving" @tap="saveSetting">
          {{ saving ? '保存中…' : '保存设置' }}
        </button>
      </view>

      <view class="section-title"><text>我的</text></view>
      <view class="card menu">
        <view class="menu-row" @tap="go('/pages/records/records')">
          <view class="menu-icon display">录</view>
          <view class="menu-body">
            <text class="menu-name">吃了什么</text>
            <text class="muted">全部记录，可按天翻看</text>
          </view>
          <text class="arrow">›</text>
        </view>
        <view class="menu-row" @tap="go('/pages/stats/stats')">
          <view class="menu-icon display">数</view>
          <view class="menu-body">
            <text class="menu-name">每日数据</text>
            <text class="muted">花费趋势、排行与导出</text>
          </view>
          <text class="arrow">›</text>
        </view>
        <view class="menu-row" @tap="go('/pages/theme/theme')">
          <view class="menu-icon display">装</view>
          <view class="menu-body">
            <text class="menu-name">主题与外观</text>
            <text class="muted">配色、样式与背景图</text>
          </view>
          <text class="arrow">›</text>
        </view>
        <view class="menu-row" @tap="openRoutes">
          <view class="menu-icon display">路</view>
          <view class="menu-body">
            <text class="menu-name">意图路由表</text>
            <text class="muted">看看聊天助手能识别哪些意图</text>
          </view>
          <text class="arrow">›</text>
        </view>
      </view>

      <view class="about">
        <text class="muted">食光 · 人间有味是清欢</text>
        <text class="about-line display">我食故我在，认真吃好每一餐</text>
      </view>

      <button class="btn line logout" @tap="logout">退出登录</button>
    </view>

    <view v-if="showRoutes" class="sheet-mask" @tap="closeRoutes">
      <view class="sheet" @tap.stop>
        <view class="sheet-head">
          <view class="col">
            <text class="sheet-title display">意图路由</text>
            <text class="muted">按优先级匹配，未命中时交给通用问答</text>
          </view>
          <text class="sheet-close" @tap="closeRoutes">关闭</text>
        </view>
        <view v-if="routes.length" class="route-list">
          <view v-for="item in routes" :key="item.routeCode" class="route-row">
            <view class="row between">
              <text class="route-name">{{ item.routeName }}</text>
              <text class="route-priority">P{{ item.priority }}</text>
            </view>
            <text class="muted route-code">{{ item.routeCode }} · {{ item.action }}</text>
            <text v-if="item.keywords" class="route-keywords">{{ item.keywords }}</text>
          </view>
        </view>
        <view v-else class="sheet-loading">暂无路由配置</view>
      </view>
    </view>
  </view>
</template>

<style scoped>
.profile {
  display: flex;
  align-items: flex-start;
  gap: 24rpx;
  padding: 26rpx 0 30rpx;
  border-bottom: 1rpx solid var(--line);
}

.avatar {
  width: 96rpx;
  height: 96rpx;
  border-radius: 2rpx;
  border: 1rpx solid var(--line);
  background: var(--primary-soft);
  color: var(--primary);
  font-size: 42rpx;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.profile-body {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 6rpx;
  padding-top: 4rpx;
}

.nickname {
  font-size: 38rpx;
  font-weight: 600;
  line-height: 1.2;
}

.handle {
  font-size: 22rpx;
  color: var(--muted);
  letter-spacing: 1rpx;
}

.week-text {
  font-size: 22rpx;
  color: var(--primary);
  margin-top: 4rpx;
}

.theme-badge {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8rpx;
  font-size: 20rpx;
  color: var(--muted);
  padding: 6rpx 0;
}

.dot {
  width: 24rpx;
  height: 24rpx;
  border-radius: 50%;
  border: 1rpx solid var(--line);
}

.settings {
  padding: 8rpx 26rpx 28rpx;
}

.setting-row {
  padding: 22rpx 0 18rpx;
}

.setting-name {
  font-size: 27rpx;
  font-weight: 600;
  margin-bottom: 4rpx;
}

.field.half {
  flex: 1;
}

.gap {
  gap: 20rpx;
}

.hint {
  display: block;
  margin-top: 10rpx;
}

.save {
  margin-top: 26rpx;
}

.menu {
  padding: 4rpx 26rpx;
}

.menu-row {
  display: flex;
  align-items: center;
  gap: 20rpx;
  padding: 24rpx 0;
  border-bottom: 1rpx solid var(--line);
}

.menu-row:last-child {
  border-bottom: none;
}

.menu-icon {
  width: 56rpx;
  height: 56rpx;
  border-radius: 2rpx;
  border: 1rpx solid var(--line);
  color: var(--primary);
  font-size: 24rpx;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}

.menu-body {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 4rpx;
}

.menu-name {
  font-size: 27rpx;
  font-weight: 600;
}

.arrow {
  color: var(--muted);
  font-size: 32rpx;
  line-height: 1;
}

.about {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 10rpx;
  margin: 44rpx 0 26rpx;
  text-align: center;
  line-height: 1.6;
}

.about-line {
  font-size: 28rpx;
  letter-spacing: 2rpx;
  color: var(--text);
}

.logout {
  color: #a1432b;
  border-color: rgba(161, 67, 43, 0.28);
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
  max-height: 76vh;
  overflow-y: auto;
  background: var(--card-solid);
  border-radius: 0;
  border-top: 2rpx solid var(--text);
  padding: 30rpx 34rpx calc(34rpx + env(safe-area-inset-bottom));
  animation: sheetUp 0.28s ease;
}

@keyframes sheetUp {
  from { transform: translateY(40rpx); opacity: 0.4; }
  to { transform: translateY(0); opacity: 1; }
}

.sheet-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  margin-bottom: 18rpx;
  padding-bottom: 18rpx;
  border-bottom: 1rpx solid var(--line);
}

.sheet-title {
  font-size: 34rpx;
  font-weight: 600;
}

.sheet-close {
  font-size: 24rpx;
  color: var(--muted);
  padding: 6rpx 10rpx;
}

.sheet-loading {
  padding: 50rpx 0;
  text-align: center;
  color: var(--muted);
  font-size: 25rpx;
}

.route-row {
  padding: 20rpx 0;
  border-bottom: 1rpx solid var(--line);
}

.route-row:last-child {
  border-bottom: none;
}

.route-name {
  font-size: 27rpx;
  font-weight: 600;
}

.route-priority {
  font-size: 20rpx;
  color: var(--primary);
  border: 1rpx solid var(--line);
  padding: 3rpx 12rpx;
  border-radius: 2rpx;
}

.route-code {
  display: block;
  margin-top: 6rpx;
}

.route-keywords {
  display: block;
  margin-top: 8rpx;
  font-size: 22rpx;
  color: var(--text);
  opacity: 0.72;
  line-height: 1.5;
}
</style>
