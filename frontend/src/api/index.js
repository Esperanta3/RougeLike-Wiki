import request from './request'

/** 认证 */
export const authApi = {
  login: (data) => request.post('/auth/login', data),
  register: (data) => request.post('/auth/register', data),
  me: () => request.get('/auth/me')
}

/** 主题 */
export const themeApi = {
  list: () => request.get('/themes'),
  detail: (id) => request.get(`/themes/${id}`)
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

/** 通宝 / 零件（共用 is_token，用 kind 区分） */
export const tokenApi = {
  page: (params) => request.get('/tokens', { params }),
  detail: (id) => request.get(`/tokens/${id}`),
  categories: (kind) => request.get('/tokens/categories', { params: { kind } }),
  // 管理员专用
  create: (data) => request.post('/tokens', data),
  update: (id, data) => request.put(`/tokens/${id}`, data),
  remove: (id) => request.delete(`/tokens/${id}`)
}

/** 环境词条（乌托邦 / 实托邦 / 岁时，带阶段效果） */
export const modifierApi = {
  page: (params) => request.get('/modifiers', { params }),
  detail: (id) => request.get(`/modifiers/${id}`),
  // 管理员专用
  create: (data) => request.post('/modifiers', data),
  update: (id, data) => request.put(`/modifiers/${id}`, data),
  remove: (id) => request.delete(`/modifiers/${id}`)
}

/** 修改申请 */
export const editRequestApi = {
  submit: (data) => request.post('/edit-requests', data),
  mine: (params) => request.get('/edit-requests/mine', { params }),
  mineStat: () => request.get('/edit-requests/mine/stat'),
  pending: (params) => request.get('/edit-requests/pending', { params }),
  review: (id, data) => request.post(`/edit-requests/${id}/review`, data),
  revisions: (params) => request.get('/edit-requests/revisions', { params }),
  rollback: (revisionId) => request.post(`/edit-requests/revisions/${revisionId}/rollback`)
}

/** 个人中心 */
export const profileApi = {
  get: () => request.get('/profile'),
  update: (data) => request.put('/profile', data)
}

/** 操作日志 */
export const logApi = {
  recent: (limit = 5) => request.get('/operation-logs/recent', { params: { limit } }),
  page: (params) => request.get('/operation-logs', { params })
}
