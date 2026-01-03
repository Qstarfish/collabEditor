<template>
  <div class="chat-sidebar">
    <div class="sidebar-header">
      <h3>Chat</h3>
      <el-button type="primary" size="small" icon="VideoCamera" @click="startVideoCall">Call</el-button>
    </div>
    
    <div class="message-list" ref="messageListRef">
      <div v-if="messages.length === 0" class="empty-state">
         No messages yet
      </div>
      
      <div 
        v-for="msg in messages" 
        :key="msg.id || msg.tempId" 
        class="message-item"
        :class="{ 'own-message': msg.userId === userStore.userInfo.id, 'system-message': msg.type === 'SYSTEM' || msg.type === 'VIDEO_CALL' }"
      >
        <div v-if="msg.type === 'MESSAGE'" class="message-content-wrapper">
            <div class="sender-name" v-if="msg.userId !== userStore.userInfo.id">
                {{ getUsername(msg.userId) }}
            </div>
            <div class="bubble">
                {{ msg.content }}
            </div>
            <div class="time">{{ formatTime(msg.createdAt) }}</div>
        </div>
        
        <div v-else-if="msg.type === 'VIDEO_CALL'" class="system-content">
             <el-icon><VideoCamera /></el-icon> 
             <span>{{ getUsername(msg.userId) }} started a video call.</span>
             <a :href="msg.content" target="_blank" class="join-btn">Join Meeting</a>
        </div>
        
        <div v-else-if="msg.type === 'SIGNAL'" class="system-content">
             <span v-if="msg.signalData?.type === 'offer'">Incoming Video Call...</span>
             <span v-else>Signal: {{ msg.signalData?.type }}</span>
             <el-button size="small" type="primary" @click="joinWebRTCCall(msg)">Accept</el-button>
        </div>
        
        <div v-else class="system-content">
            {{ msg.content }}
        </div>
      </div>
    </div>
    
    <div class="video-area" v-if="isInCall">
        <video ref="localVideo" autoplay muted playsinline class="local-video"></video>
        <div class="remote-videos">
            <video v-for="(stream, userId) in remoteStreams" :key="userId" :srcObject="stream" autoplay playsinline class="remote-video"></video>
        </div>
        <el-button type="danger" size="small" @click="leaveCall" class="hangup-btn">End Call</el-button>
    </div>

    <div class="input-area">
      <el-input 
        v-model="inputText" 
        placeholder="Type a message..." 
        @keyup.enter="sendMessage"
      >
        <template #append>
          <el-button icon="Position" @click="sendMessage" />
        </template>
      </el-input>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, onBeforeUnmount, nextTick, watch } from 'vue'
import { useUserStore } from '../stores/user'
import { VideoCamera, Position } from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'

const props = defineProps<{
  docId: string,
  collaborators: any[]
}>()

const userStore = useUserStore()
const messages = ref<any[]>([])
const inputText = ref('')
const messageListRef = ref<HTMLElement | null>(null)
let socket: WebSocket | null = null

// WebRTC
const isInCall = ref(false)
const localVideo = ref<HTMLVideoElement | null>(null)
const localStream = ref<MediaStream | null>(null)
const remoteStreams = ref<Record<number, MediaStream>>({})
const peerConnections = ref<Record<number, RTCPeerConnection>>({})

const connect = () => {
    const protocol = location.protocol === 'https:' ? 'wss' : 'ws'
    const wsUrl = `${protocol}://${location.host}/ws/chat?docId=${props.docId}&token=${userStore.token}`
    
    socket = new WebSocket(wsUrl)
    
    socket.onopen = () => {
        console.log('[Chat] Connected')
    }
    
    socket.onmessage = async (event) => {
        const payload = JSON.parse(event.data)
        if (payload.type === 'HISTORY') {
            messages.value = payload.data
            scrollToBottom()
        } else if (payload.type === 'NEW_MESSAGE') {
            messages.value.push(payload.data)
            scrollToBottom()
        } else if (payload.type === 'SIGNAL') {
            handleSignal(payload)
        }
    }
    
    socket.onclose = () => {
        console.log('[Chat] Disconnected')
    }
}

const sendMessage = () => {
    if (!inputText.value.trim() || !socket) return
    
    const msg = {
        type: 'MESSAGE',
        content: inputText.value
    }
    
    socket.send(JSON.stringify(msg))
    inputText.value = ''
}

const startVideoCall = async () => {
    if (!socket) return
    
    // Simple WebRTC Signaling: Send "offer" intent to everyone (Mesh)
    // For simplicity, we just init local stream and wait for others to join?
    // Or we send an "INVITE" message.
    
    isInCall.value = true
    await initLocalStream()
    
    // Send invitation as a chat message
    const msg = {
        type: 'VIDEO_CALL',
        content: 'Started a video call'
    }
    socket.send(JSON.stringify(msg))
}

const joinWebRTCCall = async (inviteMsg: any) => {
    isInCall.value = true
    await initLocalStream()
    
    // Send "JOIN" signal to the caller (inviteMsg.userId)
    // Actually for Mesh, we should connect to everyone.
    // Simplified: Just connect to the caller for 1-on-1 now.
    createPeerConnection(inviteMsg.userId, true)
}

const initLocalStream = async () => {
    try {
        localStream.value = await navigator.mediaDevices.getUserMedia({ video: true, audio: true })
        if (localVideo.value) {
            localVideo.value.srcObject = localStream.value
        }
    } catch (e) {
        ElMessage.error('Failed to access camera/mic')
    }
}

const createPeerConnection = async (targetUserId: number, initiator: boolean) => {
    const pc = new RTCPeerConnection({
        iceServers: [{ urls: 'stun:stun.l.google.com:19302' }]
    })
    
    peerConnections.value[targetUserId] = pc
    
    localStream.value?.getTracks().forEach(track => {
        pc.addTrack(track, localStream.value!)
    })
    
    pc.ontrack = (event) => {
        remoteStreams.value[targetUserId] = event.streams[0]
    }
    
    pc.onicecandidate = (event) => {
        if (event.candidate) {
            sendSignal(targetUserId, { type: 'candidate', candidate: event.candidate })
        }
    }
    
    if (initiator) {
        const offer = await pc.createOffer()
        await pc.setLocalDescription(offer)
        sendSignal(targetUserId, { type: 'offer', sdp: offer })
    }
    
    return pc
}

const handleSignal = async (payload: any) => {
    const { senderId, signalData } = payload
    // If we are not in call, ignore? Or show incoming?
    // For now, assume we clicked accept or are in call.
    
    if (!peerConnections.value[senderId]) {
        if (signalData.type === 'offer') {
             // Incoming offer
             if (!isInCall.value) {
                 // Auto accept or waiting for user to click accept?
                 // If we are here, we might not have initialized stream.
                 // Ideally user clicks "Accept" on the UI message which calls joinWebRTCCall.
                 return 
             }
             await createPeerConnection(senderId, false)
        } else {
            return
        }
    }
    
    const pc = peerConnections.value[senderId]
    
    if (signalData.type === 'offer') {
        await pc.setRemoteDescription(new RTCSessionDescription(signalData.sdp))
        const answer = await pc.createAnswer()
        await pc.setLocalDescription(answer)
        sendSignal(senderId, { type: 'answer', sdp: answer })
    } else if (signalData.type === 'answer') {
        await pc.setRemoteDescription(new RTCSessionDescription(signalData.sdp))
    } else if (signalData.type === 'candidate') {
        await pc.addIceCandidate(new RTCIceCandidate(signalData.candidate))
    }
}

const sendSignal = (targetUserId: number, data: any) => {
    if (!socket) return
    socket.send(JSON.stringify({
        type: 'SIGNAL',
        targetUserId: targetUserId,
        senderId: userStore.userInfo.id,
        signalData: data
    }))
}

const leaveCall = () => {
    isInCall.value = false
    localStream.value?.getTracks().forEach(t => t.stop())
    localStream.value = null
    Object.values(peerConnections.value).forEach(pc => pc.close())
    peerConnections.value = {}
    remoteStreams.value = {}
}

const getUsername = (userId: number) => {
    if (userId === userStore.userInfo.id) return 'Me'
    const u = props.collaborators.find(c => c.userId === userId)
    return u ? u.username : `User ${userId}`
}

const formatTime = (timeStr: string) => {
    if (!timeStr) return ''
    const date = new Date(timeStr)
    return date.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })
}

const scrollToBottom = () => {
    nextTick(() => {
        if (messageListRef.value) {
            messageListRef.value.scrollTop = messageListRef.value.scrollHeight
        }
    })
}

onMounted(() => {
    connect()
})

onBeforeUnmount(() => {
    if (socket) socket.close()
})
</script>

<style scoped>
.chat-sidebar {
  display: flex;
  flex-direction: column;
  height: 100%;
  background: white;
  border-left: 1px solid #ddd;
}
.sidebar-header {
  padding: 10px 15px;
  border-bottom: 1px solid #eee;
  display: flex;
  justify-content: space-between;
  align-items: center;
  background: #f5f7fa;
}
.sidebar-header h3 {
    margin: 0;
    font-size: 16px;
}
.message-list {
    flex: 1;
    overflow-y: auto;
    padding: 15px;
    display: flex;
    flex-direction: column;
    gap: 10px;
}
.empty-state {
    text-align: center;
    color: #999;
    margin-top: 50px;
    font-size: 12px;
}
.message-item {
    max-width: 85%;
    align-self: flex-start;
}
.message-item.own-message {
    align-self: flex-end;
}
.message-item.own-message .bubble {
    background: #409EFF;
    color: white;
    border-radius: 12px 12px 0 12px;
}
.message-item.own-message .sender-name {
    display: none; 
}
.message-item.system-message {
    align-self: center;
    max-width: 100%;
    width: 100%;
    text-align: center;
    margin: 10px 0;
}
.system-content {
    background: #f0f9eb;
    color: #67c23a;
    padding: 8px;
    border-radius: 4px;
    font-size: 12px;
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 5px;
}
.join-btn {
    background: #67c23a;
    color: white;
    text-decoration: none;
    padding: 4px 12px;
    border-radius: 12px;
    font-weight: bold;
    display: inline-block;
}
.sender-name {
    font-size: 11px;
    color: #999;
    margin-bottom: 2px;
    margin-left: 5px;
}
.bubble {
    background: #f4f4f5;
    padding: 8px 12px;
    border-radius: 12px 12px 12px 0;
    font-size: 14px;
    line-height: 1.4;
    word-break: break-word;
}
.time {
    font-size: 10px;
    color: #ccc;
    text-align: right;
    margin-top: 2px;
    margin-right: 5px;
}
.video-area {
    padding: 10px;
    background: #000;
    display: flex;
    flex-direction: column;
    gap: 10px;
    height: 300px;
}
.local-video {
    width: 100%;
    height: 120px;
    object-fit: cover;
    background: #333;
    border: 1px solid #666;
}
.remote-videos {
    display: flex;
    gap: 5px;
    overflow-x: auto;
    flex: 1;
}
.remote-video {
    width: 150px;
    height: 100%;
    object-fit: cover;
    background: #222;
}
.hangup-btn {
    width: 100%;
}
.input-area {
    padding: 10px;
    border-top: 1px solid #eee;
}
</style>
