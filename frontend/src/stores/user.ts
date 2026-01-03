import { defineStore } from 'pinia'
import { ref } from 'vue'
import axios from '../api/axios'
import router from '../router'

export const useUserStore = defineStore('user', () => {
  const token = ref(localStorage.getItem('token') || '')
  const userInfo = ref<any>(null)
  const unreadCount = ref(0)

  const login = async (form: any) => {
    const res: any = await axios.post('/users/login', form)
    token.value = res.data.token
    localStorage.setItem('token', token.value)
    await fetchProfile()
    await fetchUnreadCount()
    router.push('/')
  }

  const register = async (form: any) => {
    await axios.post('/users/register', form)
  }

  const fetchProfile = async () => {
    if (!token.value) return
    try {
      const res: any = await axios.get('/users/profile')
      userInfo.value = res.data
    } catch (e) {
      // invalid token
      logout()
    }
  }

  const fetchUnreadCount = async () => {
    if (!token.value) return
    try {
        const res: any = await axios.get('/notifications', { params: { isRead: false } })
        unreadCount.value = res.data.length
    } catch (e) {
        // ignore
    }
  }

  const incrementUnread = () => {
    unreadCount.value++
  }
  
  const setUnread = (count: number) => {
    unreadCount.value = count
  }

  const logout = () => {
    token.value = ''
    userInfo.value = null
    unreadCount.value = 0
    localStorage.removeItem('token')
    router.push('/login')
  }

  return { token, userInfo, unreadCount, login, register, fetchProfile, fetchUnreadCount, incrementUnread, setUnread, logout }
})
