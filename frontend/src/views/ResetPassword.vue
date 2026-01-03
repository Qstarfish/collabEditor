<template>
  <div class="reset-container">
    <el-card class="reset-card">
      <template #header>
        <div class="card-header">
          <span>Reset Password</span>
        </div>
      </template>
      <el-form :model="form" label-width="0">
        <el-form-item>
          <el-input v-model="form.newPassword" type="password" placeholder="New Password" />
        </el-form-item>
        <el-form-item>
          <el-input v-model="form.confirmPassword" type="password" placeholder="Confirm Password" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleReset" style="width: 100%">Reset Password</el-button>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { reactive } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import axios from '../api/axios'
import { ElMessage } from 'element-plus'

const route = useRoute()
const router = useRouter()
const token = route.query.token as string

const form = reactive({
  newPassword: '',
  confirmPassword: ''
})

const handleReset = async () => {
  if (!form.newPassword || !form.confirmPassword) {
      ElMessage.warning('Please fill in all fields')
      return
  }
  if (form.newPassword !== form.confirmPassword) {
      ElMessage.error('Passwords do not match')
      return
  }
  
  try {
    await axios.post('/users/reset-password', null, {
        params: {
            token: token,
            newPassword: form.newPassword
        }
    })
    ElMessage.success('Password reset successfully')
    router.push('/login')
  } catch (e) {
    // handled
  }
}
</script>

<style scoped>
.reset-container {
  display: flex;
  justify-content: center;
  align-items: center;
  height: 100vh;
  background-color: #f5f7fa;
}
.reset-card {
  width: 400px;
}
.card-header {
  text-align: center;
  font-weight: bold;
}
</style>
