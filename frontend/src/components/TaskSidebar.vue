<template>
  <div class="task-sidebar">
    <div class="header">
      <h3>Tasks</h3>
      <el-button type="primary" size="small" icon="Plus" circle @click="showCreateForm = !showCreateForm" />
    </div>

    <!-- Create Task Form -->
    <div v-if="showCreateForm" class="create-form">
      <el-input 
        v-model="newTask.content" 
        placeholder="Task description..." 
        type="textarea" 
        :rows="2"
      />
      <div class="form-actions">
        <el-select v-model="newTask.assigneeId" placeholder="Assign to" size="small" style="width: 120px;">
          <el-option 
            v-for="user in availableAssignees" 
            :key="user.userId" 
            :label="user.username" 
            :value="user.userId" 
          />
        </el-select>
        <el-date-picker
            v-model="newTask.dueDate"
            type="date"
            placeholder="Due date"
            size="small"
            style="width: 130px;"
            value-format="YYYY-MM-DDTHH:mm:ss"
        />
      </div>
      <div class="form-buttons">
          <el-button size="small" @click="showCreateForm = false">Cancel</el-button>
          <el-button type="primary" size="small" @click="createTask" :loading="creating">Add</el-button>
      </div>
    </div>

    <!-- Task List -->
    <div class="task-list" v-loading="loading">
        <el-empty v-if="tasks.length === 0 && !loading" description="No tasks yet" />
        
        <div v-for="task in tasks" :key="task.id" class="task-item" :class="{ completed: task.status === 'COMPLETED' }">
            <div class="task-header">
                <el-tag :type="getStatusType(task.status)" size="small" class="status-tag">{{ task.status }}</el-tag>
                <div class="actions">
                     <el-button icon="Delete" link type="danger" size="small" @click="deleteTask(task.id)" v-if="isCreator(task)" />
                </div>
            </div>
            
            <div class="task-content">
                <div class="text">{{ task.content }}</div>
                <div class="meta">
                    <span v-if="task.assigneeName" class="assignee">
                        <el-icon><User /></el-icon> {{ task.assigneeName }}
                    </span>
                    <span v-if="task.dueDate" class="due-date" :class="{ overdue: isOverdue(task.dueDate) && task.status !== 'COMPLETED' }">
                        <el-icon><Calendar /></el-icon> {{ formatDate(task.dueDate) }}
                    </span>
                </div>
            </div>

            <div class="task-ops">
                 <!-- Assignee Actions -->
                 <div v-if="isAssignee(task) && task.status === 'PENDING'">
                     <el-button size="small" type="primary" plain icon="Position" @click="updateStatus(task, 'REVIEWING')">Submit for Review</el-button>
                 </div>

                 <!-- Creator Actions -->
                 <div v-if="isCreator(task) && task.status === 'REVIEWING'" style="display: flex; gap: 5px;">
                     <el-button size="small" type="success" icon="Check" @click="updateStatus(task, 'COMPLETED')">Accept</el-button>
                     <el-button size="small" type="danger" plain icon="Close" @click="updateStatus(task, 'PENDING')">Reject</el-button>
                 </div>
                 
                 <!-- Reopen -->
                 <div v-if="isCreator(task) && task.status === 'COMPLETED'">
                      <el-button size="small" link type="warning" @click="updateStatus(task, 'PENDING')">Reopen</el-button>
                 </div>
            </div>
        </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted, watch, computed } from 'vue'
import axios from '../api/axios'
import { ElMessage } from 'element-plus'
import { Plus, User, Calendar, Delete, Check, Close, Position } from '@element-plus/icons-vue'
import { useUserStore } from '../stores/user'

const props = defineProps<{
  docId: string,
  collaborators: any[]
}>()

const userStore = useUserStore()
const tasks = ref<any[]>([])
const loading = ref(false)
const showCreateForm = ref(false)
const creating = ref(false)

const newTask = reactive({
    content: '',
    assigneeId: null as number | null,
    dueDate: null as string | null
})

// Merge collaborators with current user to ensure "Myself" is available
const availableAssignees = computed(() => {
    const list = [...props.collaborators]
    if (userStore.userInfo && !list.find(c => c.userId === userStore.userInfo?.id)) {
        list.push({
            userId: userStore.userInfo.id,
            username: userStore.userInfo.username + ' (Me)'
        })
    }
    return list
})

const isCreator = (task: any) => {
    return userStore.userInfo?.id === task.creatorId
}

const isAssignee = (task: any) => {
    return userStore.userInfo?.id === task.assigneeId
}

const getStatusType = (status: string) => {
    if (status === 'COMPLETED') return 'success'
    if (status === 'REVIEWING') return 'warning'
    return 'info'
}

const fetchTasks = async () => {
    loading.value = true
    try {
        const res: any = await axios.get(`/documents/${props.docId}/tasks`)
        tasks.value = res.data
    } finally {
        loading.value = false
    }
}

const createTask = async () => {
    if (!newTask.content) return
    creating.value = true
    try {
        await axios.post(`/documents/${props.docId}/tasks`, {
            content: newTask.content,
            assigneeId: newTask.assigneeId,
            dueDate: newTask.dueDate
        })
        ElMessage.success('Task added')
        showCreateForm.value = false
        newTask.content = ''
        newTask.assigneeId = null
        newTask.dueDate = null
        fetchTasks()
    } catch (e) {
        ElMessage.error('Failed to create task')
    } finally {
        creating.value = false
    }
}

const updateStatus = async (task: any, newStatus: string) => {
    const oldStatus = task.status
    task.status = newStatus
    try {
        await axios.put(`/tasks/${task.id}/status`, { status: newStatus })
        ElMessage.success('Status updated')
    } catch (e) {
        task.status = oldStatus // Revert
        ElMessage.error('Failed to update status')
    }
}

const deleteTask = async (id: number) => {
    try {
        await axios.delete(`/tasks/${id}`)
        tasks.value = tasks.value.filter(t => t.id !== id)
    } catch (e) {
        ElMessage.error('Failed to delete')
    }
}

const formatDate = (dateStr: string) => {
    return new Date(dateStr).toLocaleDateString()
}

const isOverdue = (dateStr: string) => {
    return new Date(dateStr) < new Date()
}

onMounted(() => {
    fetchTasks()
})

defineExpose({ fetchTasks })
</script>

<style scoped>
.task-sidebar {
    height: 100%;
    display: flex;
    flex-direction: column;
    padding: 10px;
}
.header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    margin-bottom: 15px;
    padding-bottom: 10px;
    border-bottom: 1px solid #eee;
}
.header h3 {
    margin: 0;
    font-size: 16px;
}
.create-form {
    background: #f9f9f9;
    padding: 10px;
    border-radius: 4px;
    margin-bottom: 15px;
}
.form-actions {
    display: flex;
    gap: 5px;
    margin-top: 10px;
}
.form-buttons {
    margin-top: 10px;
    text-align: right;
}
.task-list {
    flex: 1;
    overflow-y: auto;
}
.task-item {
    display: flex;
    flex-direction: column;
    padding: 10px;
    border-bottom: 1px solid #f0f0f0;
    transition: background 0.2s;
}
.task-item:hover {
    background: #fafafa;
}
.task-item.completed .text {
    text-decoration: line-through;
    color: #999;
}
.task-header {
    display: flex;
    justify-content: space-between;
    align-items: center;
    margin-bottom: 5px;
}
.task-content {
    margin-bottom: 10px;
}
.task-ops {
    margin-top: 5px;
}
.text {
    font-size: 14px;
    margin-bottom: 5px;
    line-height: 1.4;
    font-weight: 500;
}
.meta {
    font-size: 12px;
    color: #999;
    display: flex;
    gap: 10px;
}
.assignee, .due-date {
    display: flex;
    align-items: center;
    gap: 3px;
}
.due-date.overdue {
    color: #f56c6c;
}
</style>
