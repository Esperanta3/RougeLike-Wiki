import request from './request'

/** 认证 */
export const authApi = {
  login: (data) => request.post('/auth/login', data),
  register: (data) => request.post('/auth/register', data),
  me: () => request.get('/auth/me')
}

/** 主题 */
export const themeApi = {
  list: () => request.get('/themes')
}

/** 藏品 */
export const relicApi = {
  page: (params) => request.get('/relics', { params }),
  detail: (id) => request.get(`/relics/${id}`),
  types: () => request.get('/relics/types'),
  toggleFavorite: (id) => request.post(`/relics/${id}/favorite`),
  // 管理员专用
  create: (data) => request.post('/relics', data),
  update: (id, data) => request.put(`/relics/${id}`, data),
  remove: (id) => request.delete(`/relics/${id}`)
}

/** 事件 */
export const eventApi = {
  page: (params) => request.get('/events', { params }),
  detail: (id) => request.get(`/events/${id}`),
  types: () => request.get('/events/types'),
  // 管理员专用
  create: (data) => request.post('/events', data),
  update: (id, data) => request.put(`/events/${id}`, data),
  remove: (id) => request.delete(`/events/${id}`)
}

/** 通宝（岁的界园志异） */
export const coinApi = {
  page: (params) => request.get('/coins', { params }),
  detail: (id) => request.get(`/coins/${id}`),
  types: () => request.get('/coins/types'),
  // 管理员专用
  create: (data) => request.post('/coins', data),
  update: (id, data) => request.put(`/coins/${id}`, data),
  remove: (id) => request.delete(`/coins/${id}`)
}

/** 修改申请 */
export const editRequestApi = {
  submit: (data) => request.post('/edit-requests', data),
  mine: (params) => request.get('/edit-requests/mine', { params }),
  mineStat: () => request.get('/edit-requests/mine/stat'),
  pending: (params) => request.get('/edit-requests/pending', { params }),
  review: (id, data) => request.post(`/edit-requests/${id}/review`, data),
  revisions: (params) => request.get('/edit-requests/revisions', { params })
}

/** 个人中心 */
export const profileApi = {
  get: () => request.get('/profile'),
  update: (data) => request.put('/profile', data)
}
