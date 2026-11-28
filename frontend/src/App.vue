<script>
import { loadThemeLocal, themeState } from '@/theme'

export default {
  onLaunch() {
    loadThemeLocal()
    const token = uni.getStorageSync('sg_token')
    const pages = getCurrentPages()
    const current = pages.length ? pages[pages.length - 1].route : ''
    if (!token && current !== 'pages/login/login') {
      uni.reLaunch({ url: '/pages/login/login' })
    }
  },
  globalData: {
    theme: themeState
  }
}
</script>

<style>
page {
  background-color: #f7f4ee;
  color: #2b2622;
  font-family: -apple-system, BlinkMacSystemFont, 'PingFang SC', 'Helvetica Neue', Arial, sans-serif;
  font-size: 28rpx;
  -webkit-font-smoothing: antialiased;
}

view,
text,
scroll-view,
input,
textarea,
picker,
button {
  box-sizing: border-box;
}

.screen {
  min-height: 100vh;
  background-color: var(--bg, #f7f4ee);
  color: var(--text, #2b2622);
  padding-bottom: 40rpx;
}

.page {
  padding: 28rpx 36rpx 140rpx;
}

/* 标题与数字用衬线字体，正文保持无衬线 */
.display {
  font-family: 'Songti SC', 'STSong', 'Noto Serif SC', 'Source Han Serif SC', serif;
  letter-spacing: 1rpx;
}

.card {
  background: var(--card, #fffdf9);
  border-radius: var(--radius, 6rpx);
  padding: 28rpx 30rpx;
  box-shadow: var(--shadow, none);
  border: 1rpx solid var(--line, rgba(60, 44, 28, 0.14));
}

.card.flat {
  padding: 24rpx 28rpx;
}

.row {
  display: flex;
  align-items: center;
}

.between {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.col {
  display: flex;
  flex-direction: column;
}

.muted {
  color: var(--muted, #8a8177);
  font-size: 24rpx;
}

.title {
  font-size: 32rpx;
  font-weight: 600;
  letter-spacing: 1rpx;
}

.section-title {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  margin: 44rpx 0 18rpx;
  padding-top: 20rpx;
  border-top: 1rpx solid var(--line, rgba(60, 44, 28, 0.14));
  font-size: 25rpx;
  font-weight: 600;
  letter-spacing: 2rpx;
}

.section-title .more {
  font-size: 23rpx;
  color: var(--muted, #8a8177);
  font-weight: 400;
  letter-spacing: 0;
}

.btn {
  margin: 0;
  padding: 0;
  font-size: 27rpx;
  line-height: 1;
  border-radius: var(--radius, 6rpx);
  border: none;
  background: transparent;
}

.btn::after {
  border: none;
}

.btn.primary {
  background: var(--primary, #a9542f);
  color: #fffdf9;
  font-weight: 600;
  padding: 24rpx 0;
  text-align: center;
  letter-spacing: 2rpx;
  box-shadow: none;
}

.btn.primary[disabled] {
  opacity: 0.5;
}

.btn.ghost {
  background: var(--primary-soft, #f3ece4);
  color: var(--primary, #a9542f);
  font-weight: 600;
  padding: 22rpx 0;
  text-align: center;
  letter-spacing: 1rpx;
}

.btn.line {
  border: 1rpx solid var(--line, rgba(60, 44, 28, 0.14));
  color: var(--text, #2b2622);
  padding: 22rpx 0;
  text-align: center;
  background: transparent;
  letter-spacing: 1rpx;
}

.btn.small {
  font-size: 24rpx;
  padding: 14rpx 28rpx;
  line-height: 1.2;
  display: inline-block;
}

.chip {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  padding: 8rpx 20rpx;
  border-radius: 2rpx;
  background: transparent;
  color: var(--muted, #8a8177);
  font-size: 23rpx;
  border: 1rpx solid var(--line, rgba(60, 44, 28, 0.14));
  margin: 0 12rpx 12rpx 0;
}

.chip.active {
  background: var(--primary, #a9542f);
  color: #fffdf9;
  border-color: var(--primary, #a9542f);
  font-weight: 600;
}

.chip.soft {
  background: var(--primary-soft, #f3ece4);
  color: var(--primary, #a9542f);
  border-color: transparent;
}

.tag {
  display: inline-block;
  padding: 4rpx 12rpx;
  border-radius: 2rpx;
  background: transparent;
  border: 1rpx solid var(--line, rgba(60, 44, 28, 0.14));
  color: var(--muted, #8a8177);
  font-size: 20rpx;
  margin-left: 10rpx;
  letter-spacing: 1rpx;
}

.divider {
  height: 1rpx;
  background: var(--line, rgba(60, 44, 28, 0.14));
  margin: 24rpx 0;
}

.input {
  background: var(--card-solid, #fffdf9);
  border: 1rpx solid var(--line, rgba(60, 44, 28, 0.14));
  border-radius: var(--radius, 6rpx);
  padding: 20rpx 22rpx;
  font-size: 28rpx;
  color: var(--text, #2b2622);
  width: 100%;
  height: 88rpx;
  line-height: 1.4;
}

.label {
  font-size: 24rpx;
  color: var(--muted, #8a8177);
  margin: 24rpx 0 10rpx;
}

.fab {
  position: fixed;
  right: 40rpx;
  bottom: 60rpx;
  width: 104rpx;
  height: 104rpx;
  border-radius: 8rpx;
  background: var(--primary, #a9542f);
  color: #fffdf9;
  font-size: 48rpx;
  line-height: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: none;
  z-index: 20;
}

.fab text {
  transform: translateY(-2rpx);
}

.empty {
  padding: 80rpx 0;
  text-align: center;
  color: var(--muted, #8a8177);
  font-size: 26rpx;
}

.skeleton {
  background: linear-gradient(90deg, rgba(0, 0, 0, 0.04), rgba(0, 0, 0, 0.08), rgba(0, 0, 0, 0.04));
  border-radius: 2rpx;
  animation: shimmer 1.2s infinite linear;
}

@keyframes shimmer {
  0% { opacity: 0.6; }
  50% { opacity: 1; }
  100% { opacity: 0.6; }
}

.fade-in {
  animation: fadeIn 0.35s ease;
}

@keyframes fadeIn {
  from { opacity: 0; transform: translateY(12rpx); }
  to { opacity: 1; transform: translateY(0); }
}
</style>
