/**
 * 推荐餐次状态：用户手动选过餐次后，在有效期内优先使用，
 * 过期自动回落到时间判断。只存在本机，不影响服务端记录。
 */
const KEY = 'sg_meal_state'
export const MEAL_HOURS = 4

export const MEAL_TYPES = [
  { value: 1, label: '早餐' },
  { value: 2, label: '午餐' },
  { value: 3, label: '晚餐' },
  { value: 4, label: '加餐' }
]

export function mealLabel(value) {
  const item = MEAL_TYPES.find((m) => m.value === Number(value))
  return item ? item.label : ''
}

export function timeMealType(date = new Date()) {
  const minutes = date.getHours() * 60 + date.getMinutes()
  if (minutes < 5 * 60) return 4
  if (minutes < 10 * 60 + 30) return 1
  if (minutes < 17 * 60 + 30) return 2
  if (minutes < 21 * 60) return 3
  return 4
}

export function getMealState() {
  const raw = uni.getStorageSync(KEY)
  if (!raw || !raw.value || !raw.expiresAt) return null
  if (Date.now() >= raw.expiresAt) {
    uni.removeStorageSync(KEY)
    return null
  }
  return raw
}

export function currentMealType(date = new Date()) {
  const state = getMealState()
  return state ? Number(state.value) : timeMealType(date)
}

export function setMealType(value) {
  if (!value) {
    uni.removeStorageSync(KEY)
    return
  }
  uni.setStorageSync(KEY, {
    value: Number(value),
    expiresAt: Date.now() + MEAL_HOURS * 60 * 60 * 1000
  })
}

export function clearMealType() {
  uni.removeStorageSync(KEY)
}

/** 给界面用的一句话说明：手动选择时提示有效期，否则说明按时间判断。 */
export function mealNote() {
  const state = getMealState()
  return state ? `手动选择 · ${MEAL_HOURS} 小时内有效` : '按当前时间判断'
}
