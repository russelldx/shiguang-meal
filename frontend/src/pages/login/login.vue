<script setup>
import { ref, computed } from 'vue'
import { authApi, themeApi } from '@/api'
import { setToken, setUser } from '@/api/request'
import { applyTheme, pageBackground, loadThemeLocal, isDark } from '@/theme'

loadThemeLocal()

const mode = ref('login')
const username = ref('demo')
const password = ref('demo123456')
const nickname = ref('')
const loading = ref(false)
const bgStyle = pageBackground()
const markSrc = computed(() => (isDark() ? '/static/shi-light.png' : '/static/shi-ink.png'))

async function submit() {
  if (loading.value) return
  if (!username.value.trim()) {
    uni.showToast({ title: '请输入用户名', icon: 'none' })
    return
  }
  if (mode.value === 'register' && password.value.length < 6) {
    uni.showToast({ title: '密码至少 6 位', icon: 'none' })
    return
  }
  loading.value = true
  try {
    const result = mode.value === 'login'
      ? await authApi.login({ username: username.value.trim(), password: password.value })
      : await authApi.register({
          username: username.value.trim(),
          password: password.value,
          nickname: nickname.value.trim()
        })
    setToken(result.token)
    setUser(result.user)
    try {
      const theme = await themeApi.get()
      applyTheme(theme)
    } catch (e) {
      // 主题读取失败不影响登录
    }
    uni.reLaunch({ url: '/pages/index/index' })
  } catch (e) {
    // 错误提示由请求层统一弹出
  } finally {
    loading.value = false
  }
}

</script>

<template>
  <view class="screen login" :style="bgStyle">
    <view class="hero">
      <view class="logo">
        <image class="logo-mark" :src="markSrc" mode="aspectFit" />
      </view>
      <view class="brand">
        <text class="brand-name display">食光</text>
        <text class="brand-sub">人间有味是清欢</text>
      </view>
    </view>

    <view class="panel card">
      <view class="tabs">
        <view class="tab" :class="{ active: mode === 'login' }" @tap="mode = 'login'">登录</view>
        <view class="tab" :class="{ active: mode === 'register' }" @tap="mode = 'register'">注册</view>
      </view>

      <view class="field">
        <text class="field-label">用户名</text>
        <input v-model="username" class="input" placeholder="3-32 位字母、数字或下划线" />
      </view>
      <view v-if="mode === 'register'" class="field">
        <text class="field-label">昵称（可选）</text>
        <input v-model="nickname" class="input" placeholder="怎么称呼你" />
      </view>
      <view class="field">
        <text class="field-label">密码</text>
        <input v-model="password" class="input" password placeholder="至少 6 位" />
      </view>

      <button class="btn primary submit" :disabled="loading" @tap="submit">
        {{ loading ? '请稍候…' : (mode === 'login' ? '进入食光' : '注册并进入') }}
      </button>
    </view>

    <view class="foot">
      <text>记录吃过什么 · 推荐吃什么 · 能吃什么</text>
      <text class="signature display">我食故我在</text>
    </view>
  </view>
</template>

<style scoped>
.login {
  min-height: 100vh;
  padding: 0 44rpx 60rpx;
  background-size: cover;
}

.hero {
  position: relative;
  padding: 120rpx 8rpx 50rpx;
}

.logo {
  width: 92rpx;
  height: 92rpx;
  border-radius: 2rpx;
  border: 1rpx solid var(--primary);
  background: var(--primary-soft);
  display: flex;
  align-items: center;
  justify-content: center;
}

.logo-mark {
  width: 70rpx;
  height: 70rpx;
}

.brand {
  margin-top: 32rpx;
  display: flex;
  flex-direction: column;
}

.brand-name {
  font-size: 68rpx;
  font-weight: 600;
  letter-spacing: 10rpx;
  color: var(--text);
}

.brand-sub {
  margin-top: 14rpx;
  font-size: 24rpx;
  color: var(--muted);
  letter-spacing: 1rpx;
}

.panel {
  margin-top: 16rpx;
  padding: 30rpx 32rpx 36rpx;
}

.tabs {
  display: flex;
  border-bottom: 1rpx solid var(--line);
  margin-bottom: 26rpx;
}

.tab {
  flex: 1;
  text-align: center;
  padding: 16rpx 0;
  font-size: 25rpx;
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
  left: 32%;
  right: 32%;
  bottom: -1rpx;
  height: 2rpx;
  background: var(--primary);
}

.field {
  margin-bottom: 24rpx;
}

.field-label {
  display: block;
  font-size: 24rpx;
  color: var(--muted);
  margin-bottom: 10rpx;
}

.submit {
  margin-top: 16rpx;
}

.foot {
  margin-top: 60rpx;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 14rpx;
  text-align: center;
  font-size: 22rpx;
  color: var(--muted);
}

.signature {
  font-size: 30rpx;
  letter-spacing: 8rpx;
  color: var(--primary);
}
</style>
