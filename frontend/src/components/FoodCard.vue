<script setup>
defineProps({
  card: { type: Object, required: true },
  showReason: { type: Boolean, default: true },
  index: { type: Number, default: 0 }
})
defineEmits(['pick'])
</script>

<template>
  <view class="food-card" @tap="$emit('pick', card)">
    <view class="num" :class="{ first: index === 0 }">{{ index + 1 }}</view>
    <view class="body">
      <view class="row between">
        <text class="name">{{ card.name }}</text>
        <text v-if="card.price !== null && card.price !== undefined" class="price">￥{{ Number(card.price).toFixed(0) }}</text>
      </view>
      <view class="meta">
        <text class="merchant">{{ card.merchantName || '手记' }}</text>
        <text class="kind">{{ card.kind === 'COMBO' ? '套餐' : '单品' }}</text>
        <text v-if="card.lastEatenDays !== null && card.lastEatenDays !== undefined" class="days">
          {{ card.lastEatenDays === 0 ? '今天吃过' : card.lastEatenDays + ' 天前' }}
        </text>
      </view>
      <text v-if="showReason && card.reason" class="reason">{{ card.reason }}</text>
    </view>
  </view>
</template>

<style scoped>
.food-card {
  display: flex;
  gap: 20rpx;
  padding: 26rpx 0;
  border-bottom: 1rpx solid var(--line);
}

.food-card:last-child {
  border-bottom: none;
}

.num {
  width: 48rpx;
  height: 48rpx;
  border-radius: 2rpx;
  border: 1rpx solid var(--line);
  background: transparent;
  color: var(--muted);
  font-family: 'Songti SC', 'STSong', 'Noto Serif SC', serif;
  font-size: 24rpx;
  font-weight: 600;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
  margin-top: 2rpx;
}

.num.first {
  background: var(--primary);
  border-color: var(--primary);
  color: #fffdf9;
}

.body {
  flex: 1;
  min-width: 0;
}

.name {
  font-size: 30rpx;
  font-weight: 600;
  flex: 1;
}

.price {
  font-family: 'Songti SC', 'STSong', 'Noto Serif SC', serif;
  font-size: 27rpx;
  color: var(--primary);
  font-weight: 600;
}

.meta {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  margin-top: 8rpx;
  font-size: 22rpx;
  color: var(--muted);
}

.merchant {
  margin-right: 16rpx;
}

.kind {
  padding: 2rpx 10rpx;
  border-radius: 2rpx;
  border: 1rpx solid var(--line);
}

.days {
  margin-left: 16rpx;
}

.reason {
  display: block;
  margin-top: 10rpx;
  font-size: 24rpx;
  line-height: 1.5;
  color: var(--text);
  opacity: 0.82;
}
</style>
