<template>
  <div class="notifications-page">
    <div class="header">
      <div class="title-area">
        <el-button icon="Back" circle @click="$router.push('/')" style="margin-right: 15px;" />
        <h2>Notification Center</h2>
      </div>
      <div class="actions">
        <el-button @click="markAllRead">Mark all as read</el-button>
        <el-button type="danger" plain @click="clearAll">Clear all</el-button>
      </div>
    </div>

    <el-tabs v-model="activeTab" @tab-change="fetchNotifications">
      <el-tab-pane label="All" name="ALL" />
      <el-tab-pane label="Mentions" name="MENTION" />
      <el-tab-pane label="Replies" name="REPLY" />
      <el-tab-pane label="Requests" name="FRIEND_REQUEST" />
      <el-tab-pane label="System" name="SYSTEM" />
    </el-tabs>

    <div class="notification-list" v-loading="loading">
      <div v-if="notifications.length === 0" class="empty-state">
        <el-empty description="No notifications" />
      </div>
      
      <div 
        v-for="item in notifications" 
        :key="item.id" 
        class="notification-item"
        :class="{ unread: !item.isRead }"
        @click="handleNotificationClick(item)"
      >
        <div class="icon">
           <el-icon v-if="item.type === 'MENTION'" color="#409EFF"><User /></el-icon>
           <el-icon v-else-if="item.type === 'REPLY'" color="#67C23A"><ChatDotRound /></el-icon>
           <el-icon v-else-if="item.type === 'FRIEND_REQUEST'" color="#F56C6C"><UserFilled /></el-icon>
           <el-icon v-else-if="item.type && item.type.startsWith('TASK')" color="#E6A23C"><List /></el-icon>
           <el-icon v-else color="#909399"><Bell /></el-icon>
        </div>
        <div class="content">
          <div class="message">{{ item.message }}</div>
          <div class="meta">
            <span class="time">{{ new Date(item.createdAt).toLocaleString() }}</span>
            <span class="type-tag">{{ item.type }}</span>
          </div>
          
          <!-- Friend Request Actions -->
          <div v-if="item.type === 'FRIEND_REQUEST' && !item.isHandled" class="request-actions" style="margin-top: 10px;">
               <el-button size="small" type="primary" @click.stop="handleRequest(item, 'ACCEPT')">Accept</el-button>
               <el-button size="small" type="danger" @click.stop="handleRequest(item, 'REJECT')">Reject</el-button>
          </div>
        </div>
        <div class="item-actions">
           <el-button v-if="!item.isRead" size="small" circle icon="Check" @click.stop="markRead(item.id)" title="Mark read" />
           <el-button size="small" circle icon="Delete" type="danger" plain @click.stop="deleteNotification(item.id)" title="Delete" />
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import axios from '../api/axios'
import { useRouter } from 'vue-router'
import { useUserStore } from '../stores/user'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ChatDotRound, Bell, List, User, Back, UserFilled } from '@element-plus/icons-vue'

const router = useRouter()
const userStore = useUserStore()
const notifications = ref<any[]>([])
const activeTab = ref('ALL')
const loading = ref(false)
const pendingRequests = ref<any[]>([])

const fetchNotifications = async () => {
  loading.value = true
  try {
    const res = await axios.get('/notifications', {
      params: {
        type: activeTab.value === 'ALL' ? undefined : activeTab.value
      }
    })
    notifications.value = res.data.map((n: any) => ({...n, isHandled: false}))
    
    // If filtering by requests, let's also fetch pending requests from API to be sure? 
    // Or relying on notifications is enough? 
    // The requirement says "Notification Center". 
    // The notification payload doesn't have requestId usually, we stored it in documentId or similar?
    // In backend: notification.setUserId(target.getId()); ... setType("FRIEND_REQUEST");
    // We didn't set requestId. So we need to find the pending request.
    
    if (activeTab.value === 'FRIEND_REQUEST' || activeTab.value === 'ALL') {
        await fetchPendingRequests()
    }
  } catch (e) {
    ElMessage.error('Failed to load notifications')
  } finally {
    loading.value = false
  }
}

const fetchPendingRequests = async () => {
    try {
        const res = await axios.get('/contacts/requests')
        const requests = res.data
        
        // Match notifications with pending requests to show action buttons
        notifications.value.forEach(n => {
             if (n.type === 'FRIEND_REQUEST' && n.documentId) {
                 // Find matching request by ID (documentId contains requestId)
                 const matchingRequest = requests.find(r => r.id === n.documentId && r.status === 'PENDING')
                 if (matchingRequest) {
                     n.isHandled = false // Show action buttons
                 } else {
                     n.isHandled = true // Hide action buttons (already handled)
                 }
             }
        })
    } catch (e) {
        console.error('Failed to fetch pending requests:', e)
    }
}

const handleRequest = async (notification: any, action: string) => {
    // We need requestId from documentId field (backend stores requestId there)
    if (!notification.documentId) {
        ElMessage.error('Request ID not found. Please refresh the page.')
        return
    }
    
    try {
        const requestId = notification.documentId
        await axios.post(`/contacts/request/${requestId}/handle`, { action })
        ElMessage.success(action === 'ACCEPT' ? 'Friend request accepted' : 'Friend request rejected')
        notification.isHandled = true
        
        // Mark the notification as read after handling
        await markRead(notification.id)
        
        // Refresh the notifications list to reflect changes
        await fetchNotifications()
        
    } catch (e: any) {
        ElMessage.error(e.response?.data?.message || 'Failed to handle request')
    }
}

const markRead = async (id: number) => {
  try {
    await axios.put(`/notifications/${id}/read`)
    // Update local state
    const item = notifications.value.find(n => n.id === id)
    if (item) item.isRead = true
    userStore.fetchUnreadCount()
  } catch (e: any) {
    console.error('Failed to mark notification as read:', e)
  }
}

const markAllRead = async () => {
  await axios.put('/notifications/read-all')
  notifications.value.forEach(n => n.isRead = true)
  userStore.fetchUnreadCount()
  ElMessage.success('All marked as read')
}

const deleteNotification = async (id: number) => {
  await axios.delete(`/notifications/${id}`)
  notifications.value = notifications.value.filter(n => n.id !== id)
  userStore.fetchUnreadCount()
  ElMessage.success('Deleted')
}

const clearAll = async () => {
  try {
    await ElMessageBox.confirm('Clear all notifications?', 'Warning', { type: 'warning' })
    await axios.delete('/notifications/clear')
    notifications.value = []
    userStore.fetchUnreadCount()
    ElMessage.success('Cleared')
  } catch (e) {
    // cancelled
  }
}

const handleNotificationClick = (item: any) => {
  // Only mark as read, don't trigger any other actions
  if (!item.isRead) {
    markRead(item.id)
  }
  
  // Navigate to relevant page based on notification type
  if (item.documentId && item.type !== 'FRIEND_REQUEST' && item.type !== 'FRIEND_ACCEPTED') {
    if (item.type === 'TASK_ASSIGNED' || item.type === 'TASK_COMPLETED') {
        router.push({
            path: `/editor/${item.documentId}`,
            query: { tab: 'tasks' }
        })
    } else if (item.type === 'MENTION' || item.type === 'REPLY') {
        router.push({
            path: `/editor/${item.documentId}`,
            query: { tab: 'comments' }
        })
    } else {
        router.push(`/editor/${item.documentId}`)
    }
  }
  // For friend requests, don't navigate - user should use Accept/Reject buttons
}

onMounted(() => {
  fetchNotifications()
})
</script>

<style scoped>
.notifications-page {
  padding: 20px;
  max-width: 800px;
  margin: 0 auto;
}
.title-area {
  display: flex;
  align-items: center;
}
.header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 20px;
}
.notification-list {
  background: white;
  border-radius: 8px;
  box-shadow: 0 2px 12px 0 rgba(0, 0, 0, 0.1);
  min-height: 200px;
}
.notification-item {
  display: flex;
  align-items: center;
  padding: 15px 20px;
  border-bottom: 1px solid #eee;
  cursor: pointer;
  transition: background-color 0.2s;
}
.notification-item:last-child {
  border-bottom: none;
}
.notification-item:hover {
  background-color: #f5f7fa;
}
.notification-item.unread {
  background-color: #f0f9eb;
}
.notification-item.unread:hover {
  background-color: #e1f3d8;
}
.icon {
  margin-right: 15px;
  font-size: 20px;
  display: flex;
  align-items: center;
}
.content {
  flex: 1;
}
.message {
  font-size: 14px;
  color: #333;
  margin-bottom: 5px;
}
.meta {
  font-size: 12px;
  color: #999;
  display: flex;
  gap: 10px;
}
.type-tag {
  background: #eee;
  padding: 0 4px;
  border-radius: 4px;
  font-size: 10px;
}
.item-actions {
  opacity: 0; /* Show on hover */
  transition: opacity 0.2s;
}
.notification-item:hover .item-actions {
  opacity: 1;
}
</style>
