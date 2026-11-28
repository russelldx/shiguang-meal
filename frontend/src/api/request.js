import { BASE_URL } from '@/config'

const TOKEN_KEY = 'sg_token'
const USER_KEY = 'sg_user'

export function getToken() {
  return uni.getStorageSync(TOKEN_KEY) || ''
}

export function setToken(token) {
  uni.setStorageSync(TOKEN_KEY, token)
}

export function clearToken() {
  uni.removeStorageSync(TOKEN_KEY)
  uni.removeStorageSync(USER_KEY)
}

export function getUser() {
  return uni.getStorageSync(USER_KEY) || null
}

export function setUser(user) {
  uni.setStorageSync(USER_KEY, user)
}

function handleUnauthorized() {
  clearToken()
  const pages = getCurrentPages()
  const current = pages.length ? pages[pages.length - 1].route : ''
  if (current !== 'pages/login/login') {
    uni.reLaunch({ url: '/pages/login/login' })
  }
}

/**
 * 统一请求：自动带 satoken，统一取 Result.data，失败弹出后端提示。
 */
export function request(options) {
  const { url, method = 'GET', data, auth = true } = options
  return new Promise((resolve, reject) => {
    uni.request({
      url: BASE_URL + url,
      method,
      data,
      timeout: 60000,
      header: {
        'Content-Type': 'application/json',
        ...(auth && getToken() ? { satoken: getToken() } : {})
      },
      success(res) {
        if (res.statusCode === 401) {
          handleUnauthorized()
          reject(new Error('未登录'))
          return
        }
        const body = res.data || {}
        if (res.statusCode >= 200 && res.statusCode < 300 && body.code === 200) {
          resolve(body.data)
          return
        }
        const message = body.message || '请求失败'
        uni.showToast({ title: message, icon: 'none' })
        reject(new Error(message))
      },
      fail(err) {
        uni.showToast({ title: '网络不太顺，稍后再试', icon: 'none' })
        reject(err)
      }
    })
  })
}

export function uploadImage(url, filePath) {
  return new Promise((resolve, reject) => {
    uni.uploadFile({
      url: BASE_URL + url,
      filePath,
      name: 'file',
      header: { satoken: getToken() },
      success(res) {
        try {
          const body = JSON.parse(res.data)
          if (body.code === 200) {
            resolve(body.data)
          } else {
            uni.showToast({ title: body.message || '上传失败', icon: 'none' })
            reject(new Error(body.message))
          }
        } catch (e) {
          reject(e)
        }
      },
      fail(err) {
        uni.showToast({ title: '上传失败', icon: 'none' })
        reject(err)
      }
    })
  })
}

export function downloadFile(url) {
  return new Promise((resolve, reject) => {
    uni.downloadFile({
      url: BASE_URL + url,
      header: { satoken: getToken() },
      success(res) {
        if (res.statusCode === 200) {
          resolve(res.tempFilePath)
        } else {
          uni.showToast({ title: '导出失败', icon: 'none' })
          reject(new Error('导出失败'))
        }
      },
      fail(err) {
        uni.showToast({ title: '导出失败', icon: 'none' })
        reject(err)
      }
    })
  })
}
