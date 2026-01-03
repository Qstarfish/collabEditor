<template>
  <div class="forgot-container">
    <el-card class="forgot-card">
      <template #header>
        <div class="card-header">
          <span>Forgot Password</span>
        </div>
      </template>
      <div v-if="!submitted">
        <el-form :model="form" label-width="0">
          <el-form-item>
            <el-input v-model="form.email" placeholder="Enter your email" />
          </el-form-item>
          <el-form-item>
            <el-button type="primary" @click="handleSubmit" style="width: 100%">Send Reset Link</el-button>
          </el-form-item>
          <div class="links">
             <router-link to="/login">Back to Login</router-link>
          </div>
        </el-form>
      </div>
      <div v-else class="success-message">
        <el-result
          icon="success"
          title="Email Sent"
          sub-title="Please check your email for the reset link."
        >
          <template #extra>
             <p>Debug Token (Dev Only): {{ debugToken }}</p>
             <el-button type="primary" @click="$router.push(`/reset-password?token=${debugToken}`)">Go to Reset (Simulated)</el-button>
          </template>
        </el-result>
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import axios from '../api/axios'
import { ElMessage } from 'element-plus'

const form = reactive({
  email: ''
})
const submitted = ref(false)
const debugToken = ref('')

const handleSubmit = async () => {
  if (!form.email) return
  try {
    // Note: Backend returns the token directly for simulation purposes
    const res: any = await axios.post('/users/forgot-password', null, {
        params: { email: form.email }
    })
    debugToken.value = res.data
    submitted.value = true
    ElMessage.success('Reset link sent')
  } catch (e) {
    // handled by axios interceptor
  }
}
</script>

<style scoped>
.forgot-container {
  display: flex;
  justify-content: center;
  align-items: center;
  height: 100vh;
  background-color: #f5f7fa;
}
.forgot-card {
  width: 400px;
}
.card-header {
  text-align: center;
  font-weight: bold;
}
.links {
  text-align: center;
  margin-top: 10px;
}
.success-message {
    text-align: center;
}
</style>
