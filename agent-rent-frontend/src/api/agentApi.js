import http from './http'

export const agentApi = {
  listMarket(params) {
    return http.get('/agents/market', { params })
  },
  getDetail(id) {
    return http.get(`/agents/${id}`)
  },
  listSellerAgents() {
    return http.get('/seller/agents')
  },
  getSellerDetail(id) {
    return http.get(`/seller/agents/${id}`)
  },
  createAgent(data) {
    return http.post('/seller/agents', data)
  },
  updateAgent(id, data) {
    return http.put(`/seller/agents/${id}`, data)
  },
  updateAgentStatus(id, status) {
    return http.put(`/seller/agents/${id}/status`, { status })
  },
  uploadKnowledge(agentId, file) {
    const formData = new FormData()
    formData.append('file', file)
    return http.post(`/seller/agents/${agentId}/knowledge`, formData, {
      headers: { 'Content-Type': 'multipart/form-data' }
    })
  },
  listKnowledge(agentId) {
    return http.get(`/seller/agents/${agentId}/knowledge`)
  },
  listChunks(docId) {
    return http.get(`/seller/knowledge/${docId}/chunks`)
  },
  deleteKnowledge(docId) {
    return http.delete(`/seller/knowledge/${docId}`)
  },
  getSellerAnalytics() {
    return http.get('/seller/analytics')
  },
  listAgentTools(agentId) {
    return http.get(`/seller/agents/${agentId}/tools`)
  },
  createAgentTool(agentId, data) {
    return http.post(`/seller/agents/${agentId}/tools`, data)
  },
  deleteAgentTool(toolId) {
    return http.delete(`/seller/tools/${toolId}`)
  },
  createRental(data) {
    return http.post('/rentals', data)
  },
  listMyRentals() {
    return http.get('/rentals/my')
  },
  createApiKey(data) {
    return http.post('/api-keys', data)
  },
  listApiKeys() {
    return http.get('/api-keys')
  },
  revokeApiKey(id) {
    return http.delete(`/api-keys/${id}`)
  },
  listApiCallLogs(params) {
    return http.get('/api-keys/logs', { params })
  },
  listReviews(agentId) {
    return http.get(`/agents/${agentId}/reviews`)
  },
  createReview(agentId, data) {
    return http.post(`/agents/${agentId}/reviews`, data)
  }
}
