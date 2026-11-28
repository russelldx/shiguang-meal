<script setup>
defineProps({
  text: { type: String, default: '这里还是空的' },
  action: { type: String, default: '' }
})
defineEmits(['action'])
</script>

<template>
  <view class="empty-box">
    <view class="dot" />
    <text class="empty-text">{{ text }}</text>
    <button v-if="action" class="btn ghost small" @tap="$emit('action')">{{ action }}</button>
  </view>
</template>

<style scoped>
.empty-box {
  padding: 70rpx 0 50rpx;
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 20rpx;
}

.dot {
  width: 56rpx;
  height: 2rpx;
  border-radius: 0;
  border: none;
  background: var(--line);
}

.empty-text {
  font-size: 25rpx;
  color: var(--muted);
}
</style>
