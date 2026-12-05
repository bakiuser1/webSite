import { defineStore } from 'pinia'

export const useUserStore = defineStore('user', {
  state: () => ({
    token: localStorage.getItem('token') || '',
    username: localStorage.getItem('username') || '',
    avatarUrl: localStorage.getItem('avatarUrl') || '',
  }),
  getters: {
    isLoggedIn: (state) => !!state.token,
  },
  actions: {
    setLogin(token: string, username: string, avatarUrl?: string | null) {
      this.token = token
      this.username = username
      this.avatarUrl = avatarUrl || ''
      localStorage.setItem('token', token)
      localStorage.setItem('username', username)
      if (avatarUrl) localStorage.setItem('avatarUrl', avatarUrl)
      else localStorage.removeItem('avatarUrl')
    },
    setAvatar(avatarUrl: string) {
      this.avatarUrl = avatarUrl
      localStorage.setItem('avatarUrl', avatarUrl)
    },
    logout() {
      this.token = ''
      this.username = ''
      this.avatarUrl = ''
      localStorage.removeItem('token')
      localStorage.removeItem('username')
      localStorage.removeItem('avatarUrl')
    },
  },
})
