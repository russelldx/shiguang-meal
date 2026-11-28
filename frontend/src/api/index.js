import { request, uploadImage, downloadFile } from './request'

export const authApi = {
  login: (data) => request({ url: '/api/auth/login', method: 'POST', data, auth: false }),
  register: (data) => request({ url: '/api/auth/register', method: 'POST', data, auth: false }),
  logout: () => request({ url: '/api/auth/logout', method: 'POST' }),
  me: () => request({ url: '/api/auth/me' })
}

export const homeApi = {
  home: (mealType) => request({ url: `/api/home${mealType ? '?mealType=' + mealType : ''}` }),
  rank: (limit = 10) => request({ url: `/api/rank/week?limit=${limit}` })
}

export const catalogApi = {
  merchants: (type) => request({ url: `/api/catalog/merchants${type ? '?type=' + type : ''}` }),
  createMerchant: (data) => request({ url: '/api/catalog/merchants', method: 'POST', data }),
  updateMerchant: (id, data) => request({ url: `/api/catalog/merchants/${id}`, method: 'PUT', data }),
  deleteMerchant: (id) => request({ url: `/api/catalog/merchants/${id}`, method: 'DELETE' }),
  foods: (params = {}) => {
    const query = Object.entries(params)
      .filter(([, v]) => v !== undefined && v !== null && v !== '')
      .map(([k, v]) => `${k}=${encodeURIComponent(v)}`)
      .join('&')
    return request({ url: `/api/catalog/foods${query ? '?' + query : ''}` })
  },
  food: (id) => request({ url: `/api/catalog/foods/${id}` }),
  createFood: (data) => request({ url: '/api/catalog/foods', method: 'POST', data }),
  updateFood: (id, data) => request({ url: `/api/catalog/foods/${id}`, method: 'PUT', data }),
  deleteFood: (id) => request({ url: `/api/catalog/foods/${id}`, method: 'DELETE' }),
  dicts: (kind) => request({ url: `/api/catalog/dicts${kind ? '?kind=' + kind : ''}` }),
  createDict: (data) => request({ url: '/api/catalog/dicts', method: 'POST', data }),
  deleteDict: (id) => request({ url: `/api/catalog/dicts/${id}`, method: 'DELETE' })
}

export const mealApi = {
  list: (params = {}) => {
    const query = Object.entries(params)
      .filter(([, v]) => v !== undefined && v !== null && v !== '')
      .map(([k, v]) => `${k}=${encodeURIComponent(v)}`)
      .join('&')
    return request({ url: `/api/meals${query ? '?' + query : ''}` })
  },
  detail: (id) => request({ url: `/api/meals/${id}` }),
  create: (data) => request({ url: '/api/meals', method: 'POST', data }),
  update: (id, data) => request({ url: `/api/meals/${id}`, method: 'PUT', data }),
  remove: (id) => request({ url: `/api/meals/${id}`, method: 'DELETE' })
}

export const statsApi = {
  stats: (params = {}) => {
    const query = Object.entries(params)
      .filter(([, v]) => v !== undefined && v !== null && v !== '')
      .map(([k, v]) => `${k}=${encodeURIComponent(v)}`)
      .join('&')
    return request({ url: `/api/stats${query ? '?' + query : ''}` })
  },
  day: (date) => request({ url: `/api/stats/day/${date}` }),
  earliest: () => request({ url: '/api/stats/earliest' }),
  export: (from, to) => downloadFile(`/api/stats/export?from=${from}&to=${to}`)
}

export const recommendApi = {
  random: (mealType) => request({ url: `/api/recommend/random?mealType=${mealType}` }),
  recent: (mealType) => request({ url: `/api/recommend/recent?mealType=${mealType}` }),
  taste: () => request({ url: '/api/recommend/taste' }),
  ai: (data) => request({ url: '/api/recommend/ai', method: 'POST', data })
}

export const chatApi = {
  send: (data) => request({ url: '/api/chat', method: 'POST', data }),
  conversations: () => request({ url: '/api/chat/conversations' }),
  messages: (id) => request({ url: `/api/chat/conversations/${id}/messages` })
}

export const themeApi = {
  get: () => request({ url: '/api/theme' }),
  save: (data) => request({ url: '/api/theme', method: 'PUT', data }),
  upload: (filePath) => uploadImage('/api/theme/background', filePath)
}

export const settingApi = {
  get: () => request({ url: '/api/settings' }),
  save: (data) => request({ url: '/api/settings', method: 'PUT', data })
}

export const agentApi = {
  routes: () => request({ url: '/api/agent/routes' })
}
