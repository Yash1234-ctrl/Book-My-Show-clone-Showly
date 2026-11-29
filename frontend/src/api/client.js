import axios from 'axios'

const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  headers: { 'Content-Type': 'application/json' },
})

api.interceptors.request.use((config) => {
  const token = localStorage.getItem('showly.token')
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

api.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response?.status === 401) {
      localStorage.removeItem('showly.token')
      localStorage.removeItem('showly.user')
      window.dispatchEvent(new Event('showly:unauthorized'))
    }
    return Promise.reject(error)
  },
)

export function getErrorMessage(error, fallback = 'Something went wrong. Please try again.') {
  const responseMessage = error.response?.data?.message
  if (responseMessage) {
    return `${responseMessage} (HTTP ${error.response.status})`
  }
  if (error.response) {
    return `The API returned HTTP ${error.response.status}.`
  }
  if (error.request) {
    return `No response from the API at ${api.defaults.baseURL}. Check that the backend is running.`
  }
  return error.message || fallback
}

export default api
