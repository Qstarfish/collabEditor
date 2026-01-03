<template>
  <div class="profile-container">
    <el-card class="profile-card">
      <template #header>
        <div class="card-header">
          <span>Profile</span>
        </div>
      </template>
      <div class="avatar-section">
          <el-upload
            class="avatar-uploader"
            action=""
            :show-file-list="false"
            :http-request="handleAvatarUpload"
          >
            <img v-if="form.avatar" :src="form.avatar" class="avatar" />
            <el-icon v-else class="avatar-uploader-icon"><Plus /></el-icon>
          </el-upload>
      </div>
      <el-form :model="form" label-width="80px" class="profile-form">
        <el-form-item label="Username">
          <el-input v-model="form.username" disabled />
        </el-form-item>
        <el-form-item label="Email">
          <el-input v-model="form.email" />
        </el-form-item>
        <el-form-item label="Phone">
          <el-input v-model="form.phone" />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" @click="handleUpdate">Update Profile</el-button>
          <el-button @click="$router.push('/')">Back to Home</el-button>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { reactive, onMounted } from 'vue'
import { useUserStore } from '../stores/user'
import { ElMessage } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import axios from '../api/axios'

const userStore = useUserStore()

const form = reactive({
  username: '',
  email: '',
  phone: '',
  avatar: ''
})

onMounted(async () => {
    await userStore.fetchProfile()
    if (userStore.userInfo) {
        form.username = userStore.userInfo.username
        form.email = userStore.userInfo.email
        form.phone = userStore.userInfo.phone
        form.avatar = userStore.userInfo.avatar
    }
})

const handleUpdate = async () => {
    try {
        await axios.put('/users/profile', {
            email: form.email,
            phone: form.phone,
            avatar: form.avatar
        })
        ElMessage.success('Profile updated')
        userStore.fetchProfile()
    } catch (e) {
        // handled
    }
}

const handleAvatarUpload = async (options: any) => {
    const formData = new FormData()
    formData.append('file', options.file)
    try {
        const res: any = await axios.post('/users/avatar', formData, {
            headers: { 'Content-Type': 'multipart/form-data' }
        })
        form.avatar = res.data
        ElMessage.success('Avatar uploaded')
    } catch (e) {
        // handled
    }
}
</script>

<style scoped>
.profile-container {
  display: flex;
  justify-content: center;
  align-items: center;
  height: 100vh;
  background-color: #f5f7fa;
}
.profile-card {
  width: 500px;
}
.card-header {
  text-align: center;
  font-weight: bold;
}
.avatar-section {
    display: flex;
    justify-content: center;
    margin-bottom: 20px;
}
.avatar-uploader .avatar {
  width: 100px;
  height: 100px;
  display: block;
  border-radius: 50%;
}
.avatar-uploader .el-upload {
  border: 1px dashed var(--el-border-color);
  border-radius: 6px;
  cursor: pointer;
  position: relative;
  overflow: hidden;
  transition: var(--el-transition-duration-fast);
}
.avatar-uploader .el-upload:hover {
  border-color: var(--el-color-primary);
}
.avatar-uploader-icon {
  font-size: 28px;
  color: #8c939d;
  width: 100px;
  height: 100px;
  text-align: center;
  line-height: 100px;
  border: 1px solid #ddd;
  border-radius: 50%;
}
</style>
