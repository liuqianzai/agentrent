import http from './http'

export const tradeApi = {
  login(data) {
    return http.post('/auth/login', data)
  },
  register(data) {
    return http.post('/auth/register', data)
  },
  getMe() {
    return http.get('/auth/me')
  },
  updateProfile(data) {
    return http.put('/users/profile', data)
  },
  getSellerProfile(userId) {
    return http.get(`/users/${userId}/seller-profile`)
  },
  getWallet() {
    return http.get('/wallet')
  },
  recharge(amount) {
    return http.post('/wallet/recharge', { amount })
  },
  listTransactions(params) {
    return http.get('/wallet/transactions', { params })
  },
  listDemands(params) {
    return http.get('/custom/demands', { params })
  },
  getDemandDetail(id) {
    return http.get(`/custom/demands/${id}`)
  },
  createDemand(data) {
    return http.post('/custom/demands', data)
  },
  submitBid(demandId, data) {
    return http.post(`/custom/demands/${demandId}/bids`, data)
  },
  selectBid(demandId, bidId) {
    return http.post(`/custom/demands/${demandId}/select-bid/${bidId}`)
  },
  createDirectOrder(data) {
    return http.post('/custom/orders/direct', data)
  },
  listMyOrders(role) {
    return http.get('/custom/orders', { params: role ? { role } : {} })
  },
  getOrderDetail(id) {
    return http.get(`/custom/orders/${id}`)
  },
  acceptOrder(id) {
    return http.put(`/custom/orders/${id}/accept`)
  },
  rejectOrder(id) {
    return http.put(`/custom/orders/${id}/reject`)
  },
  deliverOrder(id, data) {
    return http.put(`/custom/orders/${id}/deliver`, data)
  },
  confirmOrder(id) {
    return http.put(`/custom/orders/${id}/confirm`)
  },
  revisionOrder(id, remark) {
    return http.put(`/custom/orders/${id}/revision`, { remark })
  },
  disputeOrder(id, remark) {
    return http.put(`/custom/orders/${id}/dispute`, { remark })
  },
  listMessages(targetType, targetId) {
    return http.get('/custom/messages', { params: { targetType, targetId } })
  },
  sendMessage(data) {
    return http.post('/custom/messages', data)
  },
  getUnreadCount() {
    return http.get('/custom/messages/unread-count')
  },
  markRead(targetType, targetId) {
    return http.put('/custom/messages/read', null, { params: { targetType, targetId } })
  },
  getAdminDashboard() {
    return http.get('/admin/dashboard')
  },
  listPendingAgents() {
    return http.get('/admin/agents/pending')
  },
  auditAgent(id, data) {
    return http.put(`/admin/agents/${id}/audit`, data)
  },
  listDisputedOrders() {
    return http.get('/admin/orders/disputed')
  },
  arbitrateOrder(id, data) {
    return http.put(`/admin/orders/${id}/arbitrate`, data)
  },
  getConfigs() {
    return http.get('/admin/configs')
  },
  updateConfigs(data) {
    return http.put('/admin/configs', data)
  }
}
