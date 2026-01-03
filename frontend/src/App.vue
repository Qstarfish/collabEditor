<template>
  <router-view></router-view>
</template>

<script setup lang="ts">
import { onMounted, onUnmounted } from 'vue'
import { useUserStore } from './stores/user'
import { ElNotification } from 'element-plus'

const userStore = useUserStore()
let ws: WebSocket | null = null

const connectNotification = () => {
    if (!userStore.token || ws) return
    
    const protocol = location.protocol === 'https:' ? 'wss' : 'ws'
    // Use token in query param
    const wsUrl = `${protocol}://${location.host}/ws/notifications?token=${userStore.token}`
    
    ws = new WebSocket(wsUrl)
    
    ws.onmessage = (event) => {
        try {
            const data = JSON.parse(event.data)
            
            // Always increment unread count for new notifications
            userStore.incrementUnread()
            
            // Handle various notification types
            if (data.type === 'invite') {
                ElNotification({
                    title: 'New Invitation',
                    message: `${data.owner} invited you to edit "${data.title}"`,
                    type: 'info',
                    duration: 0,
                    onClick: () => {
                        window.location.href = '/notifications'
                    }
                })
            } else if (data.type === 'FRIEND_REQUEST') {
                ElNotification({
                    title: 'Friend Request',
                    message: data.message,
                    type: 'success',
                    duration: 0,
                    onClick: () => {
                        window.location.href = '/notifications'
                    }
                })
            } else if (data.type === 'FRIEND_ACCEPTED') {
                ElNotification({
                    title: 'Friend Accepted',
                    message: data.message,
                    type: 'success',
                    duration: 3000,
                    onClick: () => {
                        window.location.href = '/notifications'
                    }
                })
                
                // Dispatch event for Chat.vue to refresh
                window.dispatchEvent(new CustomEvent('friend-accepted', { detail: data }))
            } else if (data.type === 'MENTION') {
                ElNotification({
                    title: 'You were mentioned',
                    message: data.message,
                    type: 'warning',
                    duration: 5000,
                    onClick: () => {
                        if (data.documentId) {
                            window.location.href = `/editor/${data.documentId}`
                        } else {
                            window.location.href = '/notifications'
                        }
                    }
                })
            } else if (data.type === 'REPLY') {
                ElNotification({
                    title: 'New Reply',
                    message: data.message,
                    type: 'info',
                    duration: 5000,
                    onClick: () => {
                        if (data.documentId) {
                            window.location.href = `/editor/${data.documentId}`
                        } else {
                            window.location.href = '/notifications'
                        }
                    }
                })
            } else if (data.type && data.type.startsWith('TASK')) {
                ElNotification({
                    title: 'Task Update',
                    message: data.message,
                    type: 'info',
                    duration: 5000,
                    onClick: () => {
                        if (data.documentId) {
                            window.location.href = `/editor/${data.documentId}?tab=tasks`
                        } else {
                            window.location.href = '/notifications'
                        }
                    }
                })
            } else {
                // Fallback generic
                if (data.message) {
                    ElNotification({
                        title: 'Notification',
                        message: data.message,
                        type: 'info',
                        duration: 3000,
                        onClick: () => {
                            window.location.href = '/notifications'
                        }
                    })
                }
            }
        } catch (e) {
            console.error('WS parse error', e)
        }
    }
    
    ws.onclose = () => {
        ws = null
        // Reconnect logic could go here
    }
}

// Watch for login
userStore.$subscribe((mutation, state) => {
    if (state.token && !ws) {
        connectNotification()
    } else if (!state.token && ws) {
        ws.close()
        ws = null
    }
})

onMounted(() => {
    connectNotification()
})

onUnmounted(() => {
    if (ws) ws.close()
})
</script>

<style>
body {
  margin: 0;
  font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, 'Helvetica Neue', Arial, sans-serif;
}
</style>
