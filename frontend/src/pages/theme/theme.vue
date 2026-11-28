<script setup>
import { ref, computed } from 'vue'
import { onShow } from '@dcloudio/uni-app'
import { themeApi } from '@/api'
import { BASE_URL } from '@/config'
import {
  PRESETS, STYLES, COLOR_SWATCHES, themeState,
  applyTheme, pickPreset, resetTheme, pageBackground, saveThemeLocal
} from '@/theme'

const saving = ref(false)
const uploading = ref(false)
const bgStyle = computed(() => pageBackground())
const currentPreset = computed(() => PRESETS.find((p) => p.id === themeState.preset) || PRESETS[0])

const primarySwatches = COLOR_SWATCHES
const accentSwatches = ['#F2B544', '#E0A6C8', '#C9D96B', '#8FBFBF', '#B08968', '#F4EDE4', '#D8A94A', '#B9B0A6']

function previewUrl(url) {
  if (!url) return ''
  return url.startsWith('http') ? url : BASE_URL + url
}

function onPreset(id) {
  pickPreset(id)
}

function onStyle(id) {
  themeState.style = id
}

function onPrimary(color) {
  themeState.primaryColor = color
}

function onAccent(color) {
  themeState.accentColor = color
}

function chooseBackground() {
  uni.chooseImage({
    count: 1,
    sizeType: ['compressed'],
    sourceType: ['album', 'camera'],
    success: async (res) => {
      const path = res.tempFilePaths[0]
      uploading.value = true
      try {
        const result = await themeApi.upload(path)
        themeState.backgroundUrl = result.url
        uni.showToast({ title: '背景已选择，记得保存', icon: 'none' })
      } finally {
        uploading.value = false
      }
    }
  })
}

function removeBackground() {
  themeState.backgroundUrl = ''
}

async function save() {
  if (saving.value) return
  saving.value = true
  try {
    const result = await themeApi.save({
      preset: themeState.preset,
      style: themeState.style,
      primaryColor: themeState.primaryColor,
      accentColor: themeState.accentColor,
      backgroundUrl: themeState.backgroundUrl || ''
    })
    applyTheme(result)
    saveThemeLocal()
    uni.showToast({ title: '外观已保存', icon: 'none' })
  } finally {
    saving.value = false
  }
}

function reset() {
  uni.showModal({
    title: '恢复默认外观',
    content: '会回到暖阳配色、柔和样式，并移除背景图。',
    confirmColor: '#A9542F',
    success: async (res) => {
      if (!res.confirm) return
      resetTheme()
      await save()
    }
  })
}

async function load() {
  try {
    const theme = await themeApi.get()
    applyTheme(theme)
  } catch (e) {
    // 使用本地缓存
  }
}

onShow(load)
</script>

<template>
  <view class="screen" :style="bgStyle">
    <view class="page">
      <view class="preview card">
        <text class="preview-tag">实时预览</text>
        <text class="preview-title">今天吃点什么</text>
        <text class="preview-sub">记录吃过什么 · 推荐吃什么 · 能吃什么</text>
        <view class="preview-row">
          <view class="preview-btn primary">就它了</view>
          <view class="preview-btn ghost">再换一个</view>
        </view>
        <view class="preview-chips">
          <view class="preview-chip active">午餐</view>
          <view class="preview-chip">晚餐</view>
          <view class="preview-chip">加餐</view>
        </view>
      </view>

      <view class="section-title"><text>预设主题</text></view>
      <view class="preset-grid">
        <view
          v-for="item in PRESETS"
          :key="item.id"
          class="preset"
          :class="{ active: themeState.preset === item.id }"
          @tap="onPreset(item.id)"
        >
          <view class="preset-swatch" :style="{ background: 'linear-gradient(135deg, ' + item.primary + ', ' + item.accent + ')' }" />
          <text class="preset-name">{{ item.name }}</text>
          <text class="preset-colors">{{ item.primary }}</text>
        </view>
      </view>

      <view class="section-title"><text>样式</text></view>
      <view class="style-grid">
        <view
          v-for="item in STYLES"
          :key="item.id"
          class="style-card"
          :class="{ active: themeState.style === item.id }"
          @tap="onStyle(item.id)"
        >
          <text class="style-name">{{ item.name }}</text>
          <text class="muted">{{ item.desc }}</text>
        </view>
      </view>

      <view class="section-title"><text>主色</text></view>
      <view class="card swatch-card">
        <view class="swatches">
          <view
            v-for="color in primarySwatches"
            :key="'p' + color"
            class="swatch"
            :class="{ active: themeState.primaryColor.toLowerCase() === color.toLowerCase() }"
            :style="{ background: color }"
            @tap="onPrimary(color)"
          />
        </view>
      </view>

      <view class="section-title"><text>辅色</text></view>
      <view class="card swatch-card">
        <view class="swatches">
          <view
            v-for="color in accentSwatches"
            :key="'a' + color"
            class="swatch"
            :class="{ active: themeState.accentColor.toLowerCase() === color.toLowerCase() }"
            :style="{ background: color }"
            @tap="onAccent(color)"
          />
        </view>
      </view>

      <view class="section-title"><text>背景图</text></view>
      <view class="card bg-card">
        <view v-if="themeState.backgroundUrl" class="bg-preview">
          <image :src="previewUrl(themeState.backgroundUrl)" mode="aspectFill" class="bg-img" />
          <view class="bg-actions">
            <text class="bg-btn" @tap="chooseBackground">更换</text>
            <text class="bg-btn danger" @tap="removeBackground">移除</text>
          </view>
        </view>
        <view v-else class="bg-empty" @tap="chooseBackground">
          <text class="bg-plus">+</text>
          <text class="muted">{{ uploading ? '上传中…' : '选一张照片作为页面背景' }}</text>
        </view>
        <text class="muted bg-tip">背景会自动加一层柔和遮罩，保证文字看得清。</text>
      </view>

      <button class="btn primary save" :disabled="saving" @tap="save">
        {{ saving ? '保存中…' : '保存外观' }}
      </button>
      <button class="btn line reset" @tap="reset">恢复默认</button>
    </view>
  </view>
</template>

<style scoped>
.preview {
  margin-top: 8rpx;
  background: var(--card);
  border-top: 2rpx solid var(--text);
}

.preview-tag {
  display: inline-block;
  font-size: 20rpx;
  letter-spacing: 3rpx;
  color: var(--primary);
}

.preview-title {
  display: block;
  font-family: 'Songti SC', 'STSong', 'Noto Serif SC', serif;
  font-size: 42rpx;
  font-weight: 600;
  letter-spacing: 1rpx;
  margin-top: 18rpx;
  color: var(--text);
}

.preview-sub {
  display: block;
  font-size: 23rpx;
  color: var(--muted);
  margin-top: 8rpx;
}

.preview-row {
  display: flex;
  gap: 16rpx;
  margin-top: 26rpx;
}

.preview-btn {
  flex: 1;
  text-align: center;
  padding: 20rpx 0;
  border-radius: var(--radius);
  font-size: 25rpx;
  font-weight: 600;
}

.preview-btn.primary {
  background: var(--primary);
  color: #fffdf9;
}

.preview-btn.ghost {
  background: transparent;
  color: var(--primary);
  border: 1rpx solid var(--line);
}

.preview-chips {
  display: flex;
  gap: 12rpx;
  margin-top: 20rpx;
}

.preview-chip {
  padding: 8rpx 22rpx;
  border-radius: 2rpx;
  background: transparent;
  color: var(--muted);
  font-size: 22rpx;
  border: 1rpx solid var(--line);
}

.preview-chip.active {
  background: var(--primary);
  color: #fffdf9;
  border-color: var(--primary);
}

.preset-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 16rpx;
}

.preset {
  background: var(--card);
  border: 1rpx solid var(--line);
  border-radius: var(--radius);
  padding: 20rpx 18rpx;
  display: flex;
  flex-direction: column;
  gap: 8rpx;
}

.preset.active {
  border-color: var(--primary);
}

.preset-swatch {
  height: 64rpx;
  border-radius: 2rpx;
}

.preset-name {
  font-size: 25rpx;
  font-weight: 600;
}

.preset-colors {
  font-size: 19rpx;
  color: var(--muted);
  text-transform: uppercase;
}

.style-grid {
  display: grid;
  grid-template-columns: repeat(3, 1fr);
  gap: 16rpx;
}

.style-card {
  background: var(--card);
  border: 1rpx solid var(--line);
  border-radius: var(--radius);
  padding: 24rpx 18rpx;
  text-align: center;
  display: flex;
  flex-direction: column;
  gap: 6rpx;
}

.style-card.active {
  border-color: var(--primary);
  background: var(--primary-soft);
}

.style-name {
  font-size: 26rpx;
  font-weight: 600;
}

.swatch-card {
  padding: 26rpx 24rpx;
}

.swatches {
  display: flex;
  flex-wrap: wrap;
  gap: 20rpx;
}

.swatch {
  width: 62rpx;
  height: 62rpx;
  border-radius: 50%;
  border: 4rpx solid var(--card-solid);
  box-shadow: 0 0 0 2rpx var(--line);
}

.swatch.active {
  box-shadow: 0 0 0 4rpx var(--primary);
  transform: scale(1.06);
}

.bg-card {
  padding: 26rpx;
}

.bg-preview {
  position: relative;
  border-radius: 2rpx;
  overflow: hidden;
}

.bg-img {
  width: 100%;
  height: 280rpx;
  display: block;
}

.bg-actions {
  position: absolute;
  right: 16rpx;
  bottom: 16rpx;
  display: flex;
  gap: 12rpx;
}

.bg-btn {
  font-size: 21rpx;
  color: #fff;
  background: rgba(0, 0, 0, 0.55);
  padding: 10rpx 20rpx;
  border-radius: 2rpx;
  letter-spacing: 1rpx;
}

.bg-btn.danger {
  background: rgba(180, 50, 40, 0.78);
}

.bg-empty {
  height: 200rpx;
  border: 1rpx dashed var(--line);
  border-radius: 2rpx;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 10rpx;
}

.bg-plus {
  font-size: 54rpx;
  color: var(--primary);
  line-height: 1;
}

.bg-tip {
  display: block;
  margin-top: 16rpx;
}

.save {
  margin-top: 40rpx;
}

.reset {
  margin-top: 20rpx;
}
</style>
