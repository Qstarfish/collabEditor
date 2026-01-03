<template>
  <div class="register-container">
    <el-card class="register-card">
      <template #header>
        <div class="card-header">
          <span>Register</span>
        </div>
      </template>
      <el-form :model="form" label-width="80px">
        <el-form-item label="Username">
          <el-input v-model="form.username" />
        </el-form-item>
        
        <el-form-item label="Reg Type">
            <el-radio-group v-model="regType">
                <el-radio label="email">Email</el-radio>
                <el-radio label="phone">Phone</el-radio>
            </el-radio-group>
        </el-form-item>

        <el-form-item v-if="regType === 'email'" label="Email">
          <el-input v-model="form.email" />
        </el-form-item>
        <el-form-item v-else label="Phone">
          <el-input v-model="form.phone" />
        </el-form-item>

        <el-form-item label="Password">
          <el-input v-model="form.password" type="password" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleRegister">Register</el-button>
          <el-button @click="$router.push('/login')">Back to Login</el-button>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useUserStore } from '../stores/user'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'

const userStore = useUserStore()
const router = useRouter()
const regType = ref('email')
const form = reactive({
  username: '',
  password: '',
  email: '',
  phone: ''
})

const handleRegister = async () => {
  try {
    // Clear the unused field to avoid confusion, though backend handles it
    if (regType.value === 'email') form.phone = ''
    else form.email = ''
    
    await userStore.register(form)
    ElMessage.success('Registration successful')
    router.push('/login')
  } catch (e) {
    // handled in axios
  }
}
</script>

<style scoped>
.register-container {
  display: flex;
  justify-content: center;
  align-items: center;
  height: 100vh;
  background-color: #f5f7fa;
}
.register-card {
  width: 400px;
}
.card-header {
  text-align: center;
  font-weight: bold;
}
</style>
