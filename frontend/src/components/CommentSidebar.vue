<template>
  <div class="comment-sidebar">
    <div class="sidebar-header">
      <h3>Comments</h3>
    </div>
    <div class="comments-list">
      <div 
        v-for="thread in threads" 
        :key="thread.threadId" 
        class="comment-thread"
        :class="{ active: activeThreadId === thread.threadId }"
        @click="$emit('focus-thread', thread.threadId)"
      >
        <div class="thread-content" v-if="!thread.resolved">
           <div 
             v-for="(comment, index) in thread.comments" 
             :key="comment.id" 
             class="comment-item"
             :class="{ 'is-root': Number(index) === 0, 'is-reply': Number(index) > 0 }"
           >
             <div class="comment-header">
               <div class="user-info">
                   <span class="username">{{ comment.username || getUsername(comment.userId) }}</span>
                   <span v-if="Number(index) > 0 && getParentUsername(thread.comments, comment.parentId)" class="reply-target-label">
                      <span style="color: #999; margin: 0 4px;">▶</span> 
                      {{ getParentUsername(thread.comments, comment.parentId) }}
                   </span>
               </div>
               <span class="time">{{ formatDate(comment.createdAt) }}</span>
             </div>
             <div class="comment-body">
               {{ comment.content }}
             </div>
             <div class="comment-footer">
                <el-button link type="primary" size="small" @click="setReplyTarget(thread.threadId, comment)">Reply</el-button>
             </div>
           </div>
           
           <div class="reply-box" style="position: relative;">
             <div v-if="replyTargets[thread.threadId]" class="reply-target-indicator">
                <span>Replying to <b>{{ replyTargets[thread.threadId].username }}</b></span>
                <el-button link size="small" type="danger" @click="clearReplyTarget(thread.threadId)">Cancel</el-button>
             </div>
             <el-input 
                v-model="replyInputs[thread.threadId]" 
                placeholder="Reply... (@ to mention)" 
                size="small"
                @keyup.enter="sendReply(thread.threadId)"
                @input="onInput($event, 'reply', thread.threadId)"
             >
                <template #append>
                  <el-button @click="sendReply(thread.threadId)">Send</el-button>
                </template>
             </el-input>
             
             <!-- Mention Suggestions for Reply -->
             <div v-if="showMentions && activeInput === 'reply' && activeThreadIdForMention === thread.threadId" class="mention-list mention-list-reply">
                <div 
                  v-for="user in filteredUsers" 
                  :key="user.userId" 
                  class="mention-item"
                  @click="selectMention(user.username)"
                >
                  {{ user.username }}
                </div>
             </div>

             <div style="text-align: right; margin-top: 5px;">
               <el-button type="info" link size="small" @click.stop="resolveThread(thread.threadId)">Resolve</el-button>
             </div>
           </div>
        </div>
      </div>
    </div>
    
    <div v-if="newCommentThreadId" class="new-comment-box" style="position: relative;">
       <h4>New Comment</h4>
       <el-input 
         ref="newCommentInputRef"
         v-model="newCommentText" 
         type="textarea" 
         placeholder="Type your comment (@ to mention)"
         rows="3"
         @input="onInput($event, 'new')"
       />
       <!-- Mention Suggestions for New Comment -->
       <div v-if="showMentions && activeInput === 'new'" class="mention-list">
          <div 
            v-for="user in filteredUsers" 
            :key="user.userId" 
            class="mention-item"
            @click="selectMention(user.username)"
          >
            {{ user.username }}
          </div>
       </div>

       <div class="new-comment-actions">
         <el-button size="small" @click="$emit('cancel-new')">Cancel</el-button>
         <el-button type="primary" size="small" @click="postNewComment">Post</el-button>
       </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, computed, watch } from 'vue'
import axios from '../api/axios'
import { useUserStore } from '../stores/user'
import { ElMessage, ElMessageBox } from 'element-plus'

const props = defineProps<{
  docId: string,
  activeThreadId: string | null,
  newCommentThreadId: string | null,
  collaborators: any[]
}>()

const emit = defineEmits(['focus-thread', 'cancel-new', 'comment-added', 'thread-resolved'])

const userStore = useUserStore()
const comments = ref<any[]>([])
const replyInputs = ref<Record<string, string>>({})
const replyTargets = ref<Record<string, any>>({}) // threadId -> { id, username }
const newCommentText = ref('')
const newCommentInputRef = ref()

// Mention Logic
const showMentions = ref(false)
const mentionQuery = ref('')
const activeInput = ref<'new' | 'reply' | null>(null)
const activeThreadIdForMention = ref<string | null>(null)

const filteredUsers = computed(() => {
    if (!mentionQuery.value) return props.collaborators
    return props.collaborators.filter(c => 
        c.username.toLowerCase().includes(mentionQuery.value.toLowerCase())
    )
})

const onInput = (val: string, type: 'new' | 'reply', threadId?: string) => {
    activeInput.value = type
    if (threadId) activeThreadIdForMention.value = threadId
    
    // Check if ends with @ or @something
    // Regex: look for @ followed by characters at the end of string
    const match = val.match(/@([^@\s]*)$/)
    if (match) {
        showMentions.value = true
        mentionQuery.value = match[1]
    } else {
        showMentions.value = false
        activeInput.value = null
    }
}

const selectMention = (username: string) => {
    const toInsert = `@${username} `
    if (activeInput.value === 'new') {
        // Replace the last @... with @username
        newCommentText.value = newCommentText.value.replace(/@([^@\s]*)$/, toInsert)
        // Focus back?
        // newCommentInputRef.value?.focus()
    } else if (activeInput.value === 'reply' && activeThreadIdForMention.value) {
        const tid = activeThreadIdForMention.value
        replyInputs.value[tid] = replyInputs.value[tid].replace(/@([^@\s]*)$/, toInsert)
    }
    showMentions.value = false
    activeInput.value = null
}

const threads = computed(() => {
  const groups: Record<string, any> = {}
  comments.value.forEach(c => {
    if (!groups[c.threadId]) {
      groups[c.threadId] = {
        threadId: c.threadId,
        comments: [],
        resolved: c.resolved
      }
    }
    groups[c.threadId].comments.push(c)
    // If any comment in thread is resolved? No, thread resolution is a flag on comments or separate?
    // In my backend, I set resolved=true for all comments in thread.
    // So if first one is resolved, thread is resolved.
    if (c.resolved) groups[c.threadId].resolved = true
  })
  // Filter out resolved threads from main view or show them separately?
  // Let's filter for now
  return Object.values(groups).filter(t => !t.resolved)
})

const fetchComments = async () => {
  try {
    const res = await axios.get(`/documents/${props.docId}/comments`)
    comments.value = res.data
  } catch (e: any) {
    // Only log if not 404 (means feature not ready or no comments yet)
    // Actually 404 means endpoint not found.
    // If we just deployed, it might be that backend hasn't restarted or path is wrong.
    // We already fixed path to /api/..., so it should work if backend is up.
    // If comments table is empty, it returns 200 []
    // So 404 means the controller is not reachable.
    console.error(e)
  }
}

const getUsername = (userId: number) => {
  const u = props.collaborators.find(c => c.userId === userId)
  return u ? u.username : 'Unknown' // Or fetch user info if not in collaborators
}

const getParentUsername = (threadComments: any[], parentId: number) => {
    if (!parentId) return null
    const parent = threadComments.find(c => c.id === parentId)
    if (parent) return parent.username || getUsername(parent.userId)
    // If parent not found in current thread list (maybe paginated?), return null
    return null
}

const setReplyTarget = (threadId: string, comment: any) => {
    replyTargets.value[threadId] = {
        id: comment.id,
        username: comment.username || getUsername(comment.userId)
    }
    // Focus input? We don't have refs for dynamic inputs easily, but user will click input.
}

const clearReplyTarget = (threadId: string) => {
    delete replyTargets.value[threadId]
}

const formatDate = (dateStr: string) => {
  return new Date(dateStr).toLocaleString()
}

const sendReply = async (threadId: string) => {
  const text = replyInputs.value[threadId]
  if (!text) return
  
  try {
    const thread = threads.value.find(t => t.threadId === threadId)
    // Use selected reply target OR default to root comment
    const target = replyTargets.value[threadId]
    const parentId = target ? target.id : thread.comments[0].id
    
    await axios.post(`/documents/${props.docId}/comments`, {
      content: text,
      threadId,
      userId: userStore.userInfo.id,
      parentId
    })
    replyInputs.value[threadId] = ''
    delete replyTargets.value[threadId] // Clear target after sending
    fetchComments()
  } catch (e) {
    ElMessage.error('Failed to reply')
  }
}

const postNewComment = async () => {
  if (!newCommentText.value) return
  try {
    await axios.post(`/documents/${props.docId}/comments`, {
      content: newCommentText.value,
      threadId: props.newCommentThreadId,
      userId: userStore.userInfo.id
    })
    newCommentText.value = ''
    emit('comment-added')
    fetchComments()
  } catch (e) {
    ElMessage.error('Failed to post comment')
  }
}

const resolveThread = async (threadId: string) => {
  try {
    await ElMessageBox.confirm(
      'Are you sure you want to resolve this comment thread? It will disappear from the list.',
      'Confirm Resolve',
      {
        confirmButtonText: 'Resolve',
        cancelButtonText: 'Cancel',
        type: 'warning',
      }
    )
    
    await axios.put(`/documents/${props.docId}/comments/resolve/${threadId}`)
    fetchComments()
    emit('thread-resolved', threadId)
  } catch (e) {
    if (e !== 'cancel') {
        ElMessage.error('Failed to resolve')
    }
  }
}

onMounted(() => {
  fetchComments()
})

defineExpose({ fetchComments })
</script>

<style scoped>
.comment-sidebar {
  width: 300px;
  background: white;
  border-left: 1px solid #ddd;
  display: flex;
  flex-direction: column;
  height: 100%;
}
.sidebar-header {
  padding: 15px;
  border-bottom: 1px solid #eee;
  background: #f5f7fa;
}
.sidebar-header h3 {
  margin: 0;
  font-size: 16px;
}
.comments-list {
  flex: 1;
  overflow-y: auto;
  padding: 10px;
}
.comment-thread {
  border: 1px solid #eee;
  border-radius: 6px;
  margin-bottom: 15px;
  padding: 10px;
  cursor: pointer;
  background: #fff;
  transition: all 0.2s;
}
.comment-thread:hover {
  box-shadow: 0 2px 8px rgba(0,0,0,0.1);
}
.comment-thread.active {
  border-color: #409EFF;
  background-color: #f0f9eb;
}
.comment-item {
  margin-bottom: 10px;
  padding-bottom: 10px;
  border-bottom: 1px dashed #eee;
}
.comment-item:last-child {
  border-bottom: none;
}
.comment-item.is-root {
  background-color: #fff;
  border-left: 3px solid #409EFF;
}

.comment-item.is-reply {
  margin-left: 20px;
  background-color: #fafafa;
  border-left: 2px solid #e0e0e0;
  padding: 8px 12px;
}

.user-info {
    display: flex;
    align-items: center;
}

.reply-target-label {
    font-size: 12px;
    color: #606266;
    margin-left: 5px;
}

.comment-footer {
    margin-top: 5px;
    text-align: right;
}

.reply-target-indicator {
    background: #f0f9eb;
    padding: 5px 10px;
    font-size: 12px;
    color: #67c23a;
    display: flex;
    justify-content: space-between;
    align-items: center;
    border-radius: 4px;
    margin-bottom: 5px;
}

.comment-header {
  font-size: 12px;
  color: #999;
  display: flex;
  justify-content: space-between;
  margin-bottom: 4px;
}
.username {
  font-weight: bold;
  color: #333;
}
.comment-body {
  font-size: 14px;
  color: #606266;
  line-height: 1.4;
  word-break: break-all;
}
.new-comment-box {
  padding: 15px;
  border-top: 1px solid #eee;
  background: #fff;
  box-shadow: 0 -2px 10px rgba(0,0,0,0.05);
}
.new-comment-box h4 {
  margin: 0 0 10px 0;
  font-size: 14px;
}
.new-comment-actions {
  margin-top: 10px;
  text-align: right;
}

.mention-list {
    position: absolute;
    bottom: 100%;
    left: 0;
    width: 200px;
    background: white;
    border: 1px solid #ddd;
    box-shadow: 0 2px 10px rgba(0,0,0,0.1);
    border-radius: 4px;
    z-index: 1000;
    max-height: 150px;
    overflow-y: auto;
}

.mention-list-reply {
    bottom: 40px; /* Adjust for reply input height */
}

.mention-item {
    padding: 8px 12px;
    cursor: pointer;
    font-size: 13px;
    color: #333;
}

.mention-item:hover {
    background-color: #f0f9eb;
    color: #409EFF;
}
</style>
