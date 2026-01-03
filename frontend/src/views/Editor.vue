<template>
  <div class="editor-container">
    <header class="editor-header">
      <div class="left">
        <el-button icon="Back" circle @click="$router.push('/')" />
        <el-input v-model="title" class="title-input" @blur="updateTitle" :disabled="!canEdit" />
        <el-tag v-if="!canEdit" type="info" style="margin-left: 10px;">Read Only</el-tag>
      </div>
      <div class="right">
        <span class="status">{{ saveStatus }}</span>
        <el-button @click="shareDialogVisible = true">Share</el-button>
        <el-button type="primary" @click="saveDocument" v-if="canEdit">Save Now</el-button>
        <el-button @click="showVersions">History</el-button>
        <el-button @click="exportDocument">Export</el-button>
      </div>
    </header>

    <!-- DEBUG INFO PANEL -->
    <!--
    <div v-if="true" style="background: #ffecec; padding: 10px; border-bottom: 1px solid red; font-size: 12px; max-height: 150px; overflow: auto;">
      <strong>DEBUG INFO:</strong><br/>
      DocID: {{ docId }}<br/>
      InitialContent (Length: {{ debugInitialContent?.length }}): {{ debugInitialContent }}<br/>
      Yjs Synced: {{ debugSynced }}<br/>
      Editor Ready: {{ !!editor }}<br/>
      Can Edit: {{ canEdit }}<br/>
      Fetch Error: {{ debugFetchError }}
    </div>
    -->

    <div class="toolbar" v-if="editor">
      <el-button-group>
        <el-button @click="editor.chain().focus().toggleBold().run()" :type="editor.isActive('bold') ? 'primary' : ''" :disabled="!canEdit">B</el-button>
        <el-button @click="editor.chain().focus().toggleItalic().run()" :type="editor.isActive('italic') ? 'primary' : ''" :disabled="!canEdit">I</el-button>
        <el-button @click="editor.chain().focus().toggleStrike().run()" :type="editor.isActive('strike') ? 'primary' : ''" :disabled="!canEdit">S</el-button>
        <el-button @click="editor.chain().focus().toggleCode().run()" :type="editor.isActive('code') ? 'primary' : ''" :disabled="!canEdit">&lt;/&gt;</el-button>
        <el-button @click="editor.chain().focus().setParagraph().run()" :type="editor.isActive('paragraph') ? 'primary' : ''" :disabled="!canEdit">P</el-button>
        <el-button @click="editor.chain().focus().toggleHeading({ level: 1 }).run()" :type="editor.isActive('heading', { level: 1 }) ? 'primary' : ''" :disabled="!canEdit">H1</el-button>
        <el-button @click="editor.chain().focus().toggleHeading({ level: 2 }).run()" :type="editor.isActive('heading', { level: 2 }) ? 'primary' : ''" :disabled="!canEdit">H2</el-button>
        <el-button @click="editor.chain().focus().toggleBulletList().run()" :type="editor.isActive('bulletList') ? 'primary' : ''" :disabled="!canEdit">UL</el-button>
        <el-button @click="editor.chain().focus().toggleOrderedList().run()" :type="editor.isActive('orderedList') ? 'primary' : ''" :disabled="!canEdit">OL</el-button>
        <el-button @click="addComment">Add Comment</el-button>
        <el-button @click="toggleSidebar('comments')" :type="showSidebar && sidebarTab === 'comments' ? 'primary' : ''" title="Comments">
            💬 Comments
        </el-button>
        <el-button @click="toggleSidebar('tasks')" :type="showSidebar && sidebarTab === 'tasks' ? 'primary' : ''" title="Tasks">
            📋 Tasks
        </el-button>
        <el-button @click="toggleSidebar('chat')" :type="showSidebar && sidebarTab === 'chat' ? 'primary' : ''" title="Chat">
            💬 Chat
        </el-button>
      </el-button-group>
    </div>

    <div class="editor-main">
      <bubble-menu
        class="bubble-menu"
        :tippy-options="{ duration: 100 }"
        :editor="editor"
        v-if="editor"
      >
        <button @click="addComment" class="bubble-btn" :class="{ 'is-active': editor.isActive('comment') }">
          Comment
        </button>
      </bubble-menu>

      <!-- Loading Spinner -->
      <div v-if="isLoadingContent" style="display: flex; justify-content: center; align-items: center; height: 300px; color: #666;">
         <div style="text-align: center;">
           <div style="font-size: 24px; margin-bottom: 10px;">Loading...</div>
           <div style="font-size: 12px;">Syncing collaboration data</div>
         </div>
      </div>

      <editor-content :editor="editor" class="editor-content" v-show="!isLoadingContent" />
      
      <div class="sidebar-wrapper" :class="{ open: showSidebar }">
          <div class="sidebar-tabs" style="display: flex; border-bottom: 1px solid #eee;">
             <div class="tab-item" :class="{ active: sidebarTab === 'comments' }" @click="sidebarTab = 'comments'">Comments</div>
             <div class="tab-item" :class="{ active: sidebarTab === 'tasks' }" @click="sidebarTab = 'tasks'">Tasks</div>
             <div class="tab-item" :class="{ active: sidebarTab === 'chat' }" @click="sidebarTab = 'chat'">Chat</div>
             <div class="close-btn" @click="showSidebar = false" style="margin-left: auto; padding: 10px; cursor: pointer;">✕</div>
          </div>
          
          <div v-show="sidebarTab === 'comments'" style="height: calc(100% - 40px);">
              <comment-sidebar 
                ref="sidebarRef"
                v-if="isLoaded"
                :doc-id="docId"
                :active-thread-id="activeThreadId"
                :new-comment-thread-id="newCommentThreadId"
                :collaborators="collaborators"
                @focus-thread="focusThread"
                @cancel-new="cancelNewComment"
                @comment-added="onCommentAdded"
                @thread-resolved="onThreadResolved"
              />
          </div>
          <div v-show="sidebarTab === 'tasks'" style="height: calc(100% - 40px);">
              <task-sidebar
                 ref="taskSidebarRef"
                 v-if="isLoaded"
                 :doc-id="docId"
                 :collaborators="collaborators"
              />
          </div>
          <div v-show="sidebarTab === 'chat'" style="height: calc(100% - 40px);">
              <chat-sidebar
                 v-if="isLoaded"
                 :doc-id="docId"
                 :collaborators="collaborators"
              />
          </div>
      </div>
    </div>

    <el-dialog v-model="versionDialogVisible" title="Version History" width="50%">
      <el-table :data="versions">
        <el-table-column prop="versionNumber" label="Version" width="80" />
        <el-table-column prop="createdAt" label="Time">
            <template #default="scope">
                {{ new Date(scope.row.createdAt).toLocaleString() }}
            </template>
        </el-table-column>
        <el-table-column label="Action">
          <template #default="scope">
            <el-button size="small" @click="rollback(scope.row.id)" v-if="canEdit">Restore</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-dialog>

    <el-dialog v-model="shareDialogVisible" title="Collaborators" width="50%">
        <div style="margin-bottom: 20px;">
            <el-input v-model="newCollaborator" placeholder="Username to invite" style="width: 200px; margin-right: 10px;" />
            <el-select v-model="newPermission" style="width: 100px; margin-right: 10px;">
                <el-option label="Read" value="READ" />
                <el-option label="Write" value="WRITE" />
            </el-select>
            <el-button type="primary" @click="addCollaborator">Add</el-button>
        </div>
        <el-table :data="collaborators">
            <el-table-column prop="username" label="User Name" />
            <el-table-column prop="permissionType" label="Permission" />
            <el-table-column label="Action">
                <template #default="scope">
                    <el-button type="danger" size="small" @click="removeCollaborator(scope.row.userId)">Remove</el-button>
                </template>
            </el-table-column>
        </el-table>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, onBeforeUnmount, watch, nextTick } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Editor, EditorContent, BubbleMenu } from '@tiptap/vue-3'
import StarterKit from '@tiptap/starter-kit'
import Collaboration from '@tiptap/extension-collaboration'
import CollaborationCursor from '@tiptap/extension-collaboration-cursor'
import * as Y from 'yjs'
import { WebsocketProvider } from 'y-websocket'
import axios from '../api/axios'
import { useUserStore } from '../stores/user'
import { ElMessage, ElNotification } from 'element-plus'
import MarkdownIt from 'markdown-it'
import TurndownService from 'turndown' // Import locally for fallback
import { debounce, throttle } from 'lodash'
import MarkdownWorker from '../workers/markdown.worker.js?worker' // Vite worker import
import { Comment } from '../extensions/comment'
import CommentSidebar from '../components/CommentSidebar.vue'
import TaskSidebar from '../components/TaskSidebar.vue'
import ChatSidebar from '../components/ChatSidebar.vue'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const docId = route.params.id as string
const title = ref('')
const saveStatus = ref('Saved')
const versionDialogVisible = ref(false)
const versions = ref([])

const shareDialogVisible = ref(false)
const collaborators = ref<any[]>([])
const newCollaborator = ref('')
const newPermission = ref('READ')
const canEdit = ref(false) // Default false until loaded
const isLoaded = ref(false) // Flag to prevent early auto-saves
const isLoadingContent = ref(true) // New flag for loading spinner
const isInitialized = ref(false) // Flag to ensure single content injection
const showSidebar = ref(false) // Toggle sidebar
const sidebarTab = ref('comments') // comments | tasks

// Debug refs
const debugInitialContent = ref('')
const debugSynced = ref(false)
const debugFetchError = ref('')

const activeThreadId = ref<string | null>(null)
const newCommentThreadId = ref<string | null>(null)
const sidebarRef = ref()
const taskSidebarRef = ref()
const notificationSocket = ref<WebSocket | null>(null)

const md = new MarkdownIt()
const turndownService = new TurndownService()

const worker = new MarkdownWorker()
const pendingRequests = new Map<number, { resolve: (val: string) => void, reject: (reason: any) => void, html: string }>()
let requestIdCounter = 0

worker.onmessage = (e: MessageEvent) => {
    const { type, id, markdown, error } = e.data
    const request = pendingRequests.get(id)
    
    if (request) {
        if (type === 'success') {
            request.resolve(markdown)
        } else {
            // Worker failed (expected for Turndown in Worker), fallback silently
            console.warn('Worker conversion failed, falling back to main thread:', error)
            try {
                const fallbackMarkdown = turndownService.turndown(request.html || '');
                request.resolve(fallbackMarkdown);
            } catch (e) {
                request.reject(new Error('Worker conversion failed and fallback failed: ' + e))
            }
        }
        pendingRequests.delete(id)
    }
}

worker.onerror = (e) => {
    // Suppress global worker errors to avoid console noise for known issue
    console.warn('Worker global error (handled):', e)
    e.preventDefault()
}

const convertHtmlToMarkdown = (html: string): Promise<string> => {
    // Fallback if worker fails or is not available
    if (!worker) {
        console.warn('Worker not available, falling back to main thread conversion');
        return Promise.resolve(turndownService.turndown(html || ''));
    }

    return new Promise((resolve, reject) => {
        const id = requestIdCounter++
        pendingRequests.set(id, { resolve, reject, html })
        worker.postMessage({ id, html })
        
        // Timeout safeguard
        setTimeout(() => {
            if (pendingRequests.has(id)) {
                const req = pendingRequests.get(id)
                // Fallback on timeout
                console.warn('Worker timed out, falling back to main thread');
                try {
                    const fallbackMarkdown = turndownService.turndown(html || '');
                    req?.resolve(fallbackMarkdown);
                } catch (e) {
                    req?.reject(new Error('Worker timed out and fallback failed: ' + e));
                }
                pendingRequests.delete(id)
            }
        }, 5000) // Reduced timeout to 5s for faster fallback
    })
}

const ydoc = new Y.Doc()
let provider: WebsocketProvider | null = null
const editor = ref<Editor | null>(null)

// Colors for cursors
const colors = ['#958DF1', '#F98181', '#FBBC88', '#FAF594', '#70CFF8', '#94FADB', '#B9F18D']
const getRandomColor = () => colors[Math.floor(Math.random() * colors.length)]

onMounted(async () => {
  console.log('[Editor] Component mounted, starting initialization...')
  
  await fetchDocInfo()
  await fetchCollaborators()

  // Check URL query for tab
  if (route.query.tab === 'tasks') {
      showSidebar.value = true
      sidebarTab.value = 'tasks'
  }

  // Setup Yjs WebSocket
  const protocol = location.protocol === 'https:' ? 'wss' : 'ws'
  const wsUrl = `${protocol}://${location.host}/ws/collab` 
  
  console.log('[Editor] Connecting to Yjs WebSocket:', wsUrl, 'DocID:', docId)
  
  // Pass token in params to support authentication
  provider = new WebsocketProvider(wsUrl, docId, ydoc, {
      params: {
          token: userStore.token
      }
  })

  provider.on('synced', (synced: any) => {
    debugSynced.value = synced
    console.log('[Editor] Yjs synced event:', synced, 'Initialized:', isInitialized.value, 'Initial content length:', initialContent.length)

    if (!synced) {
        return 
    }
    
    // Always hide loading spinner once synced
    isLoadingContent.value = false
    
    if (isInitialized.value) {
        return 
    }
    
    // For empty documents, we can initialize immediately without delay
    if (!initialContent || initialContent.trim() === '') {
        console.log('[Editor] Empty document - initializing immediately')
        isInitialized.value = true
        return
    }
    
    // Use a random delay to prevent race conditions when multiple users join an empty room simultaneously.
    // This allows one client to "win" and initialize the content, while others will see the content arrive.
    const randomDelay = Math.floor(Math.random() * 200) + 50
    console.log(`[Editor] Waiting ${randomDelay}ms before checking Yjs state...`)

    setTimeout(() => {
        // Double check initialization status after delay
        if (isInitialized.value) return

        const xmlFragment = ydoc.getXmlFragment('default')
        const yjsJSON = xmlFragment.toJSON()
        const yjsString = xmlFragment.toString()
        
        const isYjsEmpty = 
            !yjsJSON || 
            (Array.isArray(yjsJSON) && yjsJSON.length === 0) ||
            yjsString === '' ||
            yjsString === '<paragraph></paragraph>';

        console.log('[Editor] Yjs State Check (after delay):', { yjsString, isYjsEmpty, hasInitialContent: !!initialContent })

        if (isYjsEmpty && initialContent && initialContent.trim() !== '') {
             console.log('[Editor] Cold Start: Yjs is empty. Injecting content from DB.')
             isInitialized.value = true
             
             const contentToSet = initialContent.trim().startsWith('<') ? initialContent : md.render(initialContent)
             
             if (editor.value) {
                 const currentHTML = editor.value.getHTML()
                 // Only set if editor is STILL empty. 
                 if (editor.value.isEmpty || currentHTML === '<p></p>') {
                      editor.value.commands.setContent(contentToSet)
                 }
             }
        } else {
            console.log('[Editor] Initialization complete - Yjs has content or document is empty')
            isInitialized.value = true
        }
    }, randomDelay)
  })
  
  provider.on('connection-error', (event: any) => {
      console.error('[Editor] Yjs WebSocket Connection Error:', event)
      debugFetchError.value = 'WS Connection Error'
      // Hide loading on connection error
      isLoadingContent.value = false
  })
  
  // Initialize Editor ONLY after fetching content
  const contentToInit = initialContent ? (initialContent.trim().startsWith('<') ? initialContent : md.render(initialContent)) : ''
  console.log('[Editor] Initializing Tiptap with content length:', contentToInit.length)

  editor.value = new Editor({
    editable: canEdit.value,
    extensions: [
      StarterKit.configure({
        history: false // Disable Tiptap history in favor of Yjs
      }),
      Collaboration.configure({
        document: ydoc,
      }),
      CollaborationCursor.configure({
        provider: provider,
        user: {
          name: userStore.userInfo?.username || 'Anonymous',
          color: getRandomColor()
        }
      }),
      Comment
    ],
    // Initialize with EMPTY content to prevent Tiptap from creating a transaction immediately.
    // We will inject content only after Yjs syncs and we confirm it's empty.
    content: '', 
    onUpdate: ({ editor }) => {
        if (!canEdit.value) return
        saveStatus.value = 'Saving...'
        // Call debouncedSave directly, do not await it here as it is debounced
        debouncedSave()
    },
    // FORCE SET CONTENT ON CREATE - REMOVED PERMANENTLY
    onCreate: ({ editor }) => {
        // ABSOLUTELY DO NOT SET CONTENT HERE.
        // Any content set here is treated as a "local change" by Tiptap/Yjs.
        // If the Yjs doc is not empty (e.g. other users are online), this local change 
        // will be MERGED with the remote state, causing duplication.
        console.log('[Editor] onCreate: Editor ready. Waiting for Yjs sync...')
        // Keep loading state TRUE until synced
    },
    onSelectionUpdate: ({ editor }) => {
        if (editor.isActive('comment')) {
             activeThreadId.value = editor.getAttributes('comment').threadId
             showSidebar.value = true // Auto open when clicking on comment in text
             sidebarTab.value = 'comments'
        } else {
             activeThreadId.value = null
        }
    }
  })

  // Watch for canEdit changes to update editor editable state
  watch(canEdit, (val) => {
    editor.value?.setEditable(val)
  })

  // Setup Notification WebSocket
  const wsProto = location.protocol === 'https:' ? 'wss' : 'ws'
  notificationSocket.value = new WebSocket(`${wsProto}://${location.host}/ws/notifications?token=${userStore.token}`)
  notificationSocket.value.onmessage = (event) => {
      if (event.data === 'NEW_NOTIFICATION') {
          ElNotification({
              title: 'Notification',
              message: 'You have new comments or mentions',
              type: 'info'
          })
          sidebarRef.value?.fetchComments()
      } else if (event.data === 'REFRESH_COMMENTS') {
          // Silent update for real-time comments
          console.log('[Editor] Received REFRESH_COMMENTS signal')
          sidebarRef.value?.fetchComments()
      } else if (event.data === 'REFRESH_TASKS') {
          taskSidebarRef.value?.fetchTasks()
      }
  }
  
  // Fallback: If Yjs doesn't sync within 3 seconds, force hide loading and initialize
  // This handles offline mode or websocket failures.
  setTimeout(() => {
      console.log('[Editor] Fallback timeout check - Synced:', debugSynced.value, 'Initialized:', isInitialized.value, 'Loading:', isLoadingContent.value)
      
      // Always hide loading after timeout
      if (isLoadingContent.value) {
          console.log('[Editor] Force hiding loading spinner after timeout')
          isLoadingContent.value = false
      }
      
      if (!isInitialized.value) {
          console.log('[Editor] Force initialization after timeout')
          isInitialized.value = true
          
          // If we have initial content and editor is empty, load it
          if (initialContent && initialContent.trim() !== '' && editor.value) {
              const currentHTML = editor.value.getHTML()
              if (editor.value.isEmpty || currentHTML === '<p></p>') {
                  console.log('[Editor] Loading initial content after timeout')
                  const contentToSet = initialContent.trim().startsWith('<') ? initialContent : md.render(initialContent)
                  editor.value.commands.setContent(contentToSet)
              }
          }
      }
  }, 3000)
  
  // Additional safety net: Force hide loading after 5 seconds no matter what
  setTimeout(() => {
      if (isLoadingContent.value) {
          console.warn('[Editor] Emergency timeout: Force hiding loading spinner')
          isLoadingContent.value = false
          if (!isInitialized.value) {
              isInitialized.value = true
          }
      }
  }, 5000)
})

let initialContent = ''

const fetchDocInfo = async () => {
  try {
      const res: any = await axios.get(`/documents/${docId}`)
      console.log('[Editor] fetchDocInfo response:', res)
      
      const docData = res.data || res
      
      title.value = docData.title || 'Untitled'
      initialContent = docData.content || '' // Handle null/undefined content
      debugInitialContent.value = initialContent
      
      console.log('[Editor] Document loaded - Title:', title.value, 'Content length:', initialContent.length)
      
      // Determine permission
      if (docData.ownerId === userStore.userInfo?.id) {
          canEdit.value = true
      } else {
          // Check ACL
          try {
              const collabRes: any = await axios.get(`/documents/${docId}/collaborators`)
              const me = collabRes.data.find((c: any) => c.userId === userStore.userInfo?.id)
              if (me && me.permissionType === 'WRITE') {
                  canEdit.value = true
              } else {
                  canEdit.value = false
              }
          } catch (e) {
              canEdit.value = false
          }
      }
      
      console.log('[Editor] Permissions - canEdit:', canEdit.value)
      
      // Mark as loaded after permissions and content are set
      isLoaded.value = true
  } catch (e) {
      console.error('[Editor] Failed to load document:', e)
      ElMessage.error('Failed to load document')
      router.push('/')
  }
}

const fetchCollaborators = async () => {
    try {
        const res: any = await axios.get(`/documents/${docId}/collaborators`)
        collaborators.value = res.data
    } catch (e) {
        // Ignore if not allowed
    }
}

const addCollaborator = async () => {
    try {
        await axios.post(`/documents/${docId}/collaborators`, {
            username: newCollaborator.value,
            permission: newPermission.value
        })
        ElMessage.success('Collaborator added')
        fetchCollaborators()
        newCollaborator.value = ''
    } catch (e) {
        // handled
    }
}

const removeCollaborator = async (targetId: number) => {
    try {
        await axios.delete(`/documents/${docId}/collaborators/${targetId}`)
        ElMessage.success('Collaborator removed')
        fetchCollaborators()
    } catch (e) {
        // handled
    }
}

const updateTitle = async () => {
  await axios.put(`/documents/${docId}`, { title: title.value })
}

const autoSave = async () => {
    // Only owner or write permission can save to DB
    if (!canEdit.value || !isLoaded.value) return
    
    // Prevent saving empty content if we expect content
    const html = editor.value?.getHTML()
    // Simple check: if initial content was not empty but current is empty p tag
    if (initialContent && (html === '<p></p>' || !html)) {
         console.warn('Skipping auto-save: Content is empty but document had initial content');
         return;
    }

    // Use Worker for conversion
    const markdown = await convertHtmlToMarkdown(html || '')
    try {
        await axios.put(`/documents/${docId}`, { content: markdown })
        saveStatus.value = 'Saved'
    } catch (e) {
        saveStatus.value = 'Error saving'
    }
}

// Increase debounce to 5s to reduce server load, relying on Yjs for real-time
const debouncedSave = debounce(autoSave, 5000)

const saveDocument = async () => {
  // Only owner or write permission can save to DB
  if (!canEdit.value) {
    ElMessage.warning('You do not have permission to save.')
    return
  }

  // Cancel any pending auto-saves to prevent conflicts
  debouncedSave.cancel()

  const html = editor.value?.getHTML()
  console.log('[Editor] Saving document, HTML length:', html?.length)
  
  try {
      // Use Worker for conversion
      const markdown = await convertHtmlToMarkdown(html || '')
      console.log('[Editor] Converted Markdown length:', markdown?.length)
      
      // Ensure we are sending valid content, even if empty string
      const contentToSend = markdown || ''

      await axios.put(`/documents/${docId}`, { content: contentToSend })
      // Also save version
      await axios.post(`/documents/${docId}/versions`)
      ElMessage.success('Saved successfully')
      saveStatus.value = 'Saved' // Ensure status is updated
  } catch (e: any) {
      console.error('Save failed due to conversion or network error:', e)
      if (e.response) {
          ElMessage.error(`Save failed! Server Error: ${e.response.status}`)
      } else if (e.message && (e.message.includes('Worker') || e.message.includes('fallback'))) {
          // If fallback succeeded, we shouldn't be here. If we are here, both failed.
          ElMessage.error('Save failed! Content could not be converted.')
      } else {
           // Ignore known benign errors or handle gracefully
           ElMessage.error('Save failed! ' + (e.message || 'Unknown error'))
      }
      saveStatus.value = 'Unsaved'
  }
}

const showVersions = async () => {
  const res: any = await axios.get(`/documents/${docId}/versions`)
  versions.value = res.data
  versionDialogVisible.value = true
}

const rollback = async (versionId: number) => {
  await axios.post(`/documents/${docId}/rollback`, null, { params: { versionId } })
  ElMessage.success('Rolled back. Please refresh.')
  versionDialogVisible.value = false
  location.reload() // Simple reload to fetch new content
}

const exportDocument = () => {
    window.open(`/api/documents/${docId}/export`, '_blank')
}

const addComment = () => {
  const selection = editor.value?.state.selection
  if (!selection || selection.empty) {
      ElMessage.warning('Please select text to comment')
      return
  }

  const threadId = crypto.randomUUID()
  
  // If read-only, temporarily enable editing to allow adding comment mark
  const wasReadOnly = !editor.value?.isEditable
  if (wasReadOnly) {
      editor.value?.setEditable(true)
  }

  editor.value?.chain().focus().setComment(threadId).run()
  
  if (wasReadOnly) {
      editor.value?.setEditable(false)
  }

  newCommentThreadId.value = threadId
  activeThreadId.value = threadId
  showSidebar.value = true // Auto-open sidebar
  sidebarTab.value = 'comments'
}

const focusThread = (threadId: string) => {
  activeThreadId.value = threadId
  showSidebar.value = true // Auto-open sidebar when clicking focus
  sidebarTab.value = 'comments'
}

const toggleSidebar = (tab: string) => {
    if (showSidebar.value && sidebarTab.value === tab) {
        showSidebar.value = false
    } else {
        showSidebar.value = true
        sidebarTab.value = tab
    }
}

const cancelNewComment = () => {
    if (newCommentThreadId.value) {
        editor.value?.chain().focus().unsetComment(newCommentThreadId.value).run()
        newCommentThreadId.value = null
        activeThreadId.value = null
    }
}

const onCommentAdded = () => {
    newCommentThreadId.value = null
}

const onThreadResolved = (threadId: string) => {
    // Remove the comment mark from the editor
    const wasReadOnly = !editor.value?.isEditable
    if (wasReadOnly) {
        editor.value?.setEditable(true)
    }

    editor.value?.chain().unsetComment(threadId).run()
    
    if (wasReadOnly) {
        editor.value?.setEditable(false)
    }
    
    activeThreadId.value = null
    ElMessage.success('Comment resolved and highlight removed')
}

onBeforeUnmount(() => {
  provider?.destroy()
  ydoc.destroy()
  editor.value?.destroy()
  worker.terminate()
  notificationSocket.value?.close()
})
</script>

<style scoped>
.editor-container {
  display: flex;
  flex-direction: column;
  min-height: 100vh; /* Changed from height: 100vh */
}
.editor-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 10px 20px;
  border-bottom: 1px solid #ddd;
}
.left, .right {
  display: flex;
  align-items: center;
  gap: 10px;
}
.title-input {
  width: 300px;
}
.toolbar {
  padding: 10px;
  border-bottom: 1px solid #ddd;
  background: #f9f9f9;
}
.editor-main {
  flex: 1;
  /* overflow: auto;  Removed to allow body scroll */
  padding: 20px;
  display: flex;
  justify-content: center;
  background-color: #f5f7fa; /* Add a light background to the page */
  position: relative; /* Context for absolute sidebar */
  overflow-x: hidden; /* Prevent horizontal scroll when sidebar slides out */
}
.editor-content {
  width: 800px;
  min-height: 500px;
  height: auto; /* Allow height to grow */
  border: 1px solid #eee;
  padding: 40px;
  box-shadow: 0 2px 12px 0 rgba(0, 0, 0, 0.1);
  outline: none;
  background: white; /* Ensure background is white */
  transition: margin-right 0.3s ease; /* Smooth transition when sidebar opens */
}

/* Sidebar Wrapper for sliding animation */
.sidebar-wrapper {
    position: fixed;
    top: 60px; /* Below header/toolbar */
    right: -320px; /* Hide off-screen initially */
    width: 320px;
    height: calc(100vh - 60px);
    background: white;
    box-shadow: -2px 0 8px rgba(0,0,0,0.1);
    transition: right 0.3s cubic-bezier(0.25, 0.8, 0.25, 1);
    z-index: 100;
}

.sidebar-wrapper.open {
    right: 0;
}

/* Optional: Shift editor content when sidebar is open if screen is large enough */
@media (min-width: 1400px) {
    .sidebar-wrapper.open ~ .editor-content {
        /* margin-right: 320px;  Actually, let's just let it overlay or push? */
        /* Pushing might be better for UX so text isn't covered */
    }
    
    /* Better approach: modify editor-main layout */
}
/* TipTap Basic Styles */
:deep(.ProseMirror) {
  outline: none;
  min-height: 500px; /* Match container min-height */
}
:deep(.ProseMirror p.is-editor-empty:first-child::before) {
  color: #adb5bd;
  content: attr(data-placeholder);
  float: left;
  height: 0;
  pointer-events: none;
}
/* Collaboration Cursor */
:deep(.collaboration-cursor__caret) {
  border-left: 1px solid #0d0d0d;
  border-right: 1px solid #0d0d0d;
  margin-left: -1px;
  margin-right: -1px;
  pointer-events: none;
  position: relative;
  word-break: normal;
}
:deep(.collaboration-cursor__label) {
  border-radius: 3px 3px 3px 0;
  color: #0d0d0d;
  font-size: 12px;
  font-style: normal;
  font-weight: 600;
  left: -1px;
  line-height: normal;
  padding: 0.1rem 0.3rem;
  position: absolute;
  top: -1.4em;
  user-select: none;
  white-space: nowrap;
}

.bubble-menu {
  display: flex;
  background-color: #0d0d0d;
  padding: 0.2rem;
  border-radius: 0.5rem;
}

.bubble-btn {
  background: none;
  border: none;
  color: #fff;
  font-size: 0.85rem;
  font-weight: 500;
  padding: 0.2rem 0.5rem;
  opacity: 0.6;
  cursor: pointer;
}

.bubble-btn:hover,
.bubble-btn.is-active {
  opacity: 1;
}

:deep(.comment-highlight) {
  background-color: #fff0f6;
  border-bottom: 2px solid #ffadd2;
  cursor: pointer;
}
:deep(.comment-highlight.active-comment) {
  background-color: #ffadd2;
}
/* Sidebar Tabs */
.sidebar-tabs {
    background: #f5f7fa;
}
.tab-item {
    flex: 1;
    text-align: center;
    padding: 10px;
    cursor: pointer;
    font-size: 14px;
    color: #666;
    border-bottom: 2px solid transparent;
}
.tab-item:hover {
    color: #409EFF;
}
.tab-item.active {
    color: #409EFF;
    border-bottom-color: #409EFF;
    background: white;
}
.close-btn:hover {
    color: #f56c6c;
}
</style>
