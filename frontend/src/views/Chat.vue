<template>
  <div class="chat-container">
    <div class="sidebar">
      <div class="sidebar-header">
        <div class="header-left">
            <el-button icon="Back" circle @click="$router.push('/')" title="Back to Home" />
            <h3 style="margin-left: 10px; display: inline;">Contacts</h3>
        </div>
        <el-button type="primary" size="small" icon="Plus" circle @click="addDialogVisible = true" />
      </div>
      <div class="contact-list">
        <div 
          v-for="contact in contacts" 
          :key="contact.id" 
          class="contact-item"
          :class="{ active: currentContact?.contactUserId === contact.contactUserId }"
          @click="selectContact(contact)"
        >
          <el-avatar :size="36" :src="contact.avatar || 'https://cube.elemecdn.com/3/7c/3ea6beec64369c2642b92c6726f1epng.png'" />
          <div class="contact-info">
            <div class="name">{{ contact.username }}</div>
            <div class="last-msg" v-if="contact.lastMessage">{{ contact.lastMessage }}</div>
          </div>
          <el-badge :value="contact.unreadCount" :hidden="!contact.unreadCount" class="badge" />
        </div>
      </div>
    </div>
    
    <div class="main-chat">
      <div v-if="!currentContact" class="empty-state">
        <el-empty description="Select a contact to start chatting" />
      </div>
      <div v-else class="chat-window">
        <div class="chat-header">
          <div class="user-info">
             <el-avatar :size="32" :src="currentContact.avatar || 'https://cube.elemecdn.com/3/7c/3ea6beec64369c2642b92c6726f1epng.png'" />
             <span class="username">{{ currentContact.username }}</span>
          </div>
          <div class="actions">
             <el-button type="success" icon="VideoCamera" circle @click="startVideoCall" title="Video Call" />
             <el-button type="danger" icon="Delete" circle @click="deleteContactConfirm" title="Delete Contact" />
          </div>
        </div>
        
        <div class="message-list" ref="messageListRef">
          <div v-for="msg in messages" :key="msg.id" class="message-item" :class="{ 'own': msg.senderId === userStore.userInfo.id }">
             <!-- Avatar for other user -->
             <el-avatar v-if="msg.senderId !== userStore.userInfo.id" :size="36" :src="currentContact.avatar || 'https://cube.elemecdn.com/3/7c/3ea6beec64369c2642b92c6726f1epng.png'" class="msg-avatar" />
             
             <div class="msg-content-wrapper">
                 <div class="bubble">
                    {{ msg.content }}
                 </div>
                 <div class="time">{{ new Date(msg.createdAt).toLocaleTimeString() }}</div>
             </div>
             
             <!-- Avatar for own user -->
             <el-avatar v-if="msg.senderId === userStore.userInfo.id" :size="36" :src="userStore.userInfo.avatar || 'https://cube.elemecdn.com/3/7c/3ea6beec64369c2642b92c6726f1epng.png'" class="msg-avatar" />
          </div>
        </div>
        
        <div class="input-area">
           <el-input v-model="inputText" placeholder="Type a message..." @keyup.enter="sendMessage">
              <template #append>
                 <el-button icon="Position" @click="sendMessage" />
              </template>
           </el-input>
        </div>
      </div>
    </div>
    
    <!-- Add Contact Dialog -->
    <el-dialog v-model="addDialogVisible" title="Add Contact" width="30%">
       <el-input v-model="newContactUsername" placeholder="Enter username" />
       <template #footer>
          <el-button @click="addDialogVisible = false">Cancel</el-button>
          <el-button type="primary" @click="addContact">Add</el-button>
       </template>
    </el-dialog>
    
    <!-- Video Call Modal -->
    <el-dialog 
      v-model="videoCallVisible" 
      :title="callStatusTitle" 
      width="800px"
      :close-on-click-modal="false"
      :show-close="false"
      destroy-on-close
    >
        <div class="video-container">
            <div v-if="callStatus === 'calling'" class="calling-status">
                <el-icon class="is-loading" size="50"><Loading /></el-icon>
                <p>Calling {{ currentContact?.username }}...</p>
            </div>
            <div v-else-if="callStatus === 'incoming'" class="calling-status">
                <el-avatar :size="100" :src="incomingCallerAvatar || 'https://cube.elemecdn.com/3/7c/3ea6beec64369c2642b92c6726f1epng.png'" />
                <p>{{ incomingCallerName }} is calling you...</p>
            </div>
            
            <video v-show="callStatus === 'connected'" ref="remoteVideo" autoplay playsinline class="remote-video"></video>
            <video v-show="callStatus === 'connected'" ref="localVideo" autoplay muted playsinline class="local-video"></video>
        </div>
        <template #footer>
            <div class="call-controls">
                <!-- Incoming Call Actions -->
                <template v-if="callStatus === 'incoming'">
                     <el-button type="success" size="large" circle icon="Phone" @click="acceptCall" title="Accept" />
                     <el-button type="danger" size="large" circle icon="Close" @click="rejectCall" title="Decline" />
                </template>
                
                <!-- Active Call / Calling Actions -->
                <template v-else>
                     <el-button type="danger" size="large" circle icon="PhoneFilled" @click="endCall" title="Hang Up" />
                </template>
            </div>
        </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, onBeforeUnmount, nextTick, watch } from 'vue'
import { useUserStore } from '../stores/user'
import axios from '../api/axios'
import { ElMessage, ElNotification, ElMessageBox } from 'element-plus'
import { Plus, Position, VideoCamera, Delete, Back, Phone, PhoneFilled, Close, Loading } from '@element-plus/icons-vue'
import { computed } from 'vue'

const userStore = useUserStore()
const contacts = ref<any[]>([])
const currentContact = ref<any>(null)
const messages = ref<any[]>([])
const inputText = ref('')
const messageListRef = ref<HTMLElement | null>(null)
const addDialogVisible = ref(false)
const newContactUsername = ref('')

let socket: WebSocket | null = null

// WebRTC
const videoCallVisible = ref(false)
const callStatus = ref<'idle' | 'calling' | 'incoming' | 'connected'>('idle')
const incomingCallerName = ref('')
const incomingCallerAvatar = ref('')
const localVideo = ref<HTMLVideoElement | null>(null)
const remoteVideo = ref<HTMLVideoElement | null>(null)
let localStream: MediaStream | null = null
let peerConnection: RTCPeerConnection | null = null

const callStatusTitle = computed(() => {
    switch(callStatus.value) {
        case 'calling': return 'Calling...'
        case 'incoming': return 'Incoming Call'
        case 'connected': return 'Video Call'
        default: return 'Video Call'
    }
})

const fetchContacts = async () => {
    try {
        const res = await axios.get('/contacts')
        contacts.value = res.data
    } catch (e) {
        ElMessage.error('Failed to load contacts')
    }
}

const addContact = async () => {
    try {
        await axios.post('/contacts/request', { username: newContactUsername.value })
        ElMessage.success('Friend request sent')
        addDialogVisible.value = false
        newContactUsername.value = ''
        // fetchContacts() // No need to fetch contacts, as it's not approved yet
    } catch (e: any) {
        ElMessage.error(e.response?.data?.message || 'Failed to send request')
    }
}

const selectContact = async (contact: any) => {
    currentContact.value = contact
    contact.unreadCount = 0
    await fetchHistory(contact.contactUserId)
}

const fetchHistory = async (targetId: number) => {
    const res = await axios.get(`/chat/history/${targetId}`)
    messages.value = res.data
    scrollToBottom()
}

const scrollToBottom = () => {
    nextTick(() => {
        if (messageListRef.value) {
            messageListRef.value.scrollTop = messageListRef.value.scrollHeight
        }
    })
}

const connectSocket = () => {
    const protocol = location.protocol === 'https:' ? 'wss' : 'ws'
    const wsUrl = `${protocol}://${location.host}/ws/im?token=${userStore.token}`
    
    socket = new WebSocket(wsUrl)
    
    socket.onmessage = async (event) => {
        const payload = JSON.parse(event.data)
        if (payload.type === 'NEW_MESSAGE') {
            const msg = payload.data
            // If from current contact, append
            if (currentContact.value && 
               (msg.senderId === currentContact.value.contactUserId || msg.senderId === userStore.userInfo.id)) {
                messages.value.push(msg)
                scrollToBottom()
            } else {
                // Increment unread for that contact
                const contact = contacts.value.find(c => c.contactUserId === msg.senderId)
                if (contact) {
                    contact.unreadCount = (contact.unreadCount || 0) + 1
                    contact.lastMessage = msg.content
                }
            }
        } else if (payload.type === 'SIGNAL') {
            handleSignal(payload)
        }
    }
}

const sendMessage = () => {
    if (!inputText.value.trim() || !currentContact.value) return
    
    const msg = {
        type: 'MESSAGE',
        content: inputText.value,
        receiverId: currentContact.value.contactUserId
    }
    
    socket?.send(JSON.stringify(msg))
    inputText.value = ''
    
    // Optimistic Update: Append message immediately
    // Wait, if backend echoes it, we might duplicate? 
    // Backend echoes with NEW_MESSAGE type.
    // If we append here, we should check ID or something.
    // Usually, we append here with pending status, then update when confirmed.
    // But for simplicity, let's append it now, and if echo comes, we deduplicate or ignore if ID matches?
    // Backend assigns ID. We don't have ID here yet.
    // Let's rely on echo. But user says "no message shown".
    // It means echo is NOT working or delayed.
    // Let's verify backend: IMWebSocketHandler sends echo to sender.
    // Maybe socket is not connected?
    if (!socket || socket.readyState !== WebSocket.OPEN) {
        ElMessage.error('Connection lost. Reconnecting...')
        connectSocket()
        return
    }
}

const deleteContactConfirm = () => {
    if (!currentContact.value) return
    ElMessageBox.confirm(
        `Are you sure you want to delete ${currentContact.value.username}?`,
        'Warning',
        { type: 'warning' }
    ).then(async () => {
        try {
            await axios.delete(`/contacts/${currentContact.value.contactUserId}`)
            ElMessage.success('Deleted')
            // Refresh
            currentContact.value = null
            fetchContacts()
        } catch (e) {
            ElMessage.error('Failed to delete')
        }
    })
}

// --- WebRTC Logic ---

const startVideoCall = async () => {
    if (!currentContact.value) return
    videoCallVisible.value = true
    callStatus.value = 'calling'
    
    // Send invitation
    sendSignal(currentContact.value.contactUserId, { type: 'invite' })
}

const rejectCall = () => {
    if (pendingCallerId.value) {
        sendSignal(pendingCallerId.value, { type: 'reject' })
    }
    resetCallState()
}

const endCall = () => {
    // Determine target to notify
    const targetId = pendingCallerId.value || (currentContact.value ? currentContact.value.contactUserId : null)
    if (targetId) {
        sendSignal(targetId, { type: 'hangup' })
    }
    resetCallState()
}

const resetCallState = () => {
    videoCallVisible.value = false
    callStatus.value = 'idle'
    localStream?.getTracks().forEach(t => t.stop())
    localStream = null
    peerConnection?.close()
    peerConnection = null
    pendingOffer.value = null
    pendingCallerId.value = null
}

const initLocalStream = async () => {
    try {
        localStream = await navigator.mediaDevices.getUserMedia({ video: true, audio: true })
        nextTick(() => {
            if (localVideo.value) localVideo.value.srcObject = localStream
        })
    } catch (e) {
        ElMessage.error('Camera/Mic access denied')
    }
}

const createPeerConnection = (targetId: number, initiator: boolean) => {
    peerConnection = new RTCPeerConnection({
        iceServers: [{ urls: 'stun:stun.l.google.com:19302' }]
    })
    
    localStream?.getTracks().forEach(track => {
        peerConnection?.addTrack(track, localStream!)
    })
    
    peerConnection.ontrack = (event) => {
        if (remoteVideo.value) {
            remoteVideo.value.srcObject = event.streams[0]
        }
    }
    
    peerConnection.onicecandidate = (event) => {
        if (event.candidate) {
            sendSignal(targetId, { type: 'candidate', candidate: event.candidate })
        }
    }
    
    if (initiator) {
        peerConnection.createOffer().then(offer => {
            peerConnection?.setLocalDescription(offer)
            sendSignal(targetId, { type: 'offer', sdp: offer })
        })
    }
}

const sendSignal = (targetId: number, data: any) => {
    socket?.send(JSON.stringify({
        type: 'SIGNAL',
        targetUserId: targetId,
        signalData: data
    }))
}

const handleSignal = async (payload: any) => {
    const { senderId, signalData } = payload
    
    switch (signalData.type) {
        case 'invite':
            // Received a call
            pendingCallerId.value = senderId
            const caller = contacts.value.find(c => c.contactUserId === senderId)
            incomingCallerName.value = caller ? caller.username : 'User ' + senderId
            incomingCallerAvatar.value = caller ? caller.avatar : ''
            
            callStatus.value = 'incoming'
            videoCallVisible.value = true
            break
            
        case 'accept':
            // Call accepted by callee, start WebRTC
            if (callStatus.value === 'calling') {
                callStatus.value = 'connected'
                await initLocalStream()
                createPeerConnection(senderId, true)
            }
            break
            
        case 'reject':
            ElMessage.info('Call declined')
            resetCallState()
            break
            
        case 'hangup':
            ElMessage.info('Call ended')
            resetCallState()
            break

        case 'offer':
            if (callStatus.value === 'connected' || callStatus.value === 'incoming') { 
                pendingOffer.value = signalData.sdp
                
                await peerConnection?.setRemoteDescription(new RTCSessionDescription(signalData.sdp))
                const answer = await peerConnection?.createAnswer()
                await peerConnection?.setLocalDescription(answer!)
                sendSignal(senderId, { type: 'answer', sdp: answer })
            }
            break
            
        case 'answer':
            if (peerConnection) {
                await peerConnection.setRemoteDescription(new RTCSessionDescription(signalData.sdp))
            }
            break
            
        case 'candidate':
            if (peerConnection) {
                await peerConnection.addIceCandidate(new RTCIceCandidate(signalData.candidate))
            }
            break
    }
}

// Correct lifecycle
onMounted(() => {
    fetchContacts()
    connectSocket()
    
    // Listen for global event from App.vue
    window.addEventListener('friend-accepted', () => {
        fetchContacts()
    })
    
    // Override listener to use refined
    if (socket) {
        const original = socket.onmessage
        socket.onmessage = async (event) => {
            const payload = JSON.parse(event.data)
            if (payload.type === 'SIGNAL') {
                handleSignal(payload)
            } else {
                // Call original logic for messages
                if (payload.type === 'NEW_MESSAGE') {
                    const msg = payload.data
                    if (currentContact.value && 
                       (msg.senderId === currentContact.value.contactUserId || msg.senderId === userStore.userInfo.id)) {
                        messages.value.push(msg)
                        scrollToBottom()
                    } else {
                        const contact = contacts.value.find(c => c.contactUserId === msg.senderId)
                        if (contact) {
                            contact.unreadCount = (contact.unreadCount || 0) + 1
                        }
                    }
                } else if (payload.type === 'ERROR') {
                    ElMessage.error(payload.message)
                }
            }
        }
    }
})

onBeforeUnmount(() => {
    if (socket) socket.close()
    window.removeEventListener('friend-accepted', fetchContacts)
})

const pendingOffer = ref<any>(null)
const pendingCallerId = ref<number | null>(null)

const acceptCall = async () => {
    callStatus.value = 'connected'
    // Notify caller we accepted
    if (pendingCallerId.value) {
        sendSignal(pendingCallerId.value, { type: 'accept' })
    }
    
    // Prepare for WebRTC
    await initLocalStream()
    if (pendingCallerId.value) {
        createPeerConnection(pendingCallerId.value, false)
    }
}

// Bind template to refined function
// const acceptCall = acceptCallRefined // No longer needed as we updated the main function
</script>

<style scoped>
.chat-container {
  display: flex;
  height: 100vh;
  background: #f5f7fa;
}
.sidebar {
  width: 280px;
  background: white;
  border-right: 1px solid #e6e6e6;
  display: flex;
  flex-direction: column;
}
.sidebar-header {
  padding: 20px;
  display: flex;
  justify-content: space-between;
  align-items: center;
  border-bottom: 1px solid #f0f0f0;
}
.header-left {
    display: flex;
    align-items: center;
}
.contact-list {
  flex: 1;
  overflow-y: auto;
}
.contact-item {
  padding: 15px 20px;
  display: flex;
  align-items: center;
  cursor: pointer;
  transition: background 0.2s;
  position: relative;
}
.contact-item:hover {
  background: #f9f9f9;
}
.contact-item.active {
  background: #e6f7ff;
}
.contact-info {
  margin-left: 12px;
  flex: 1;
}
.name {
  font-weight: 500;
  color: #333;
}
.last-msg {
  font-size: 12px;
  color: #999;
  margin-top: 4px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  max-width: 150px;
}
.badge {
  margin-left: auto;
}

.main-chat {
  flex: 1;
  display: flex;
  flex-direction: column;
}
.empty-state {
  flex: 1;
  display: flex;
  justify-content: center;
  align-items: center;
}
.chat-window {
  display: flex;
  flex-direction: column;
  height: 100%;
}
.chat-header {
  padding: 15px 20px;
  background: white;
  border-bottom: 1px solid #e6e6e6;
  display: flex;
  justify-content: space-between;
  align-items: center;
}
.user-info {
    display: flex;
    align-items: center;
    gap: 10px;
}
.message-list {
  flex: 1;
  padding: 20px;
  overflow-y: auto;
  display: flex;
  flex-direction: column;
  gap: 15px;
}
.message-item {
  display: flex;
  flex-direction: row;
  align-items: flex-start;
  max-width: 80%;
  margin-bottom: 15px;
}
.message-item.own {
  align-self: flex-end;
  flex-direction: row; /* Keep row, but we place avatar at end in HTML */
  justify-content: flex-end;
}
.msg-avatar {
    flex-shrink: 0;
    margin: 0 10px;
}
.msg-content-wrapper {
    display: flex;
    flex-direction: column;
    align-items: flex-start;
}
.message-item.own .msg-content-wrapper {
    align-items: flex-end;
}
.bubble {
  padding: 10px 15px;
  background: white;
  border-radius: 12px;
  box-shadow: 0 1px 2px rgba(0,0,0,0.1);
  font-size: 14px;
  line-height: 1.5;
  position: relative;
}
.message-item.own .bubble {
  background: #95ec69;
}
.time {
  font-size: 11px;
  color: #999;
  margin-top: 4px;
  padding: 0 4px;
}
.input-area {
  padding: 20px;
  background: white;
  border-top: 1px solid #e6e6e6;
}

.video-container {
    position: relative;
    height: 500px;
    background: #000;
    border-radius: 8px;
    overflow: hidden;
}
.calling-status {
    display: flex;
    flex-direction: column;
    align-items: center;
    justify-content: center;
    height: 100%;
    color: white;
    gap: 20px;
}
.calling-status p {
    font-size: 18px;
    margin: 0;
}
.remote-video {
    width: 100%;
    height: 100%;
    object-fit: cover;
}
.local-video {
    position: absolute;
    bottom: 20px;
    right: 20px;
    width: 160px;
    height: 120px;
    object-fit: cover;
    border: 2px solid white;
    border-radius: 8px;
    background: #333;
}
.call-controls {
    display: flex;
    justify-content: center;
    gap: 20px;
}
</style>
