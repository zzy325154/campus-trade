import { defineStore } from 'pinia'
import request from '../api/request'

export const useUserStore = defineStore('user', {
  state: () => ({
    token: localStorage.getItem('token') || '',
    profile: JSON.parse(localStorage.getItem('user') || 'null')
  }),
  getters: {
    loggedIn: (state) => !!state.token
  },
  actions: {
    async login(form) {
      const data = await request.post('/auth/login', form)
      this.token = data.token
      this.profile = {
        userId: data.userId,
        nickname: data.nickname,
        creditScore: data.creditScore,
        role: data.role ?? 0
      }
      localStorage.setItem('token', data.token)
      localStorage.setItem('user', JSON.stringify(this.profile))
      return data
    },
    async register(form) {
      const data = await request.post('/auth/register', form)
      this.token = data.token
      this.profile = { userId: data.userId, nickname: form.nickname, role: data.role ?? 0 }
      localStorage.setItem('token', data.token)
      localStorage.setItem('user', JSON.stringify(this.profile))
      return data
    },
    logout() {
      this.token = ''
      this.profile = null
      localStorage.removeItem('token')
      localStorage.removeItem('user')
    },
    updateScore(score) {
      if (this.profile) {
        this.profile.creditScore = score
        localStorage.setItem('user', JSON.stringify(this.profile))
      }
    }
  }
})
