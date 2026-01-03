<template>
  <div class="doc-list-container">
    <el-header class="header">
      <div class="logo">Collab Edit</div>
      <div class="user-info">
        <el-button icon="ChatDotRound" circle @click="$router.push('/chat')" class="nav-btn" title="Chat & Calls" />
        <el-badge :value="userStore.unreadCount" :hidden="userStore.unreadCount === 0">
            <el-button icon="Bell" circle @click="$router.push('/notifications')" class="nav-btn" />
        </el-badge>
        
        <el-dropdown trigger="click">
            <span class="el-dropdown-link">
                <el-avatar :size="32" :src="userStore.userInfo?.avatar || 'https://cube.elemecdn.com/3/7c/3ea6beec64369c2642b92c6726f1epng.png'" />
                <span class="username">{{ userStore.userInfo?.username }}</span>
                <el-icon class="el-icon--right"><arrow-down /></el-icon>
            </span>
            <template #dropdown>
                <el-dropdown-menu>
                    <el-dropdown-item @click="$router.push('/profile')">Profile</el-dropdown-item>
                    <el-dropdown-item @click="$router.push('/notifications')">Notifications</el-dropdown-item>
                    <el-dropdown-item divided @click="userStore.logout">Logout</el-dropdown-item>
                </el-dropdown-menu>
            </template>
        </el-dropdown>
      </div>
    </el-header>

    <el-main>
      <el-tabs v-model="activeTab" @tab-click="handleTabClick">
        <el-tab-pane label="My Documents" name="my"></el-tab-pane>
        <el-tab-pane label="Shared with Me" name="shared"></el-tab-pane>
      </el-tabs>

      <div class="actions">
        <el-button type="primary" @click="createDialogVisible = true">New Document</el-button>
        <el-button type="warning" @click="openTemplateGallery">Template Gallery</el-button>
        <el-input
          v-model="keyword"
          placeholder="Search documents..."
          class="search-input"
          @keyup.enter="fetchDocuments"
        >
          <template #append>
            <el-button @click="fetchDocuments">Search</el-button>
          </template>
        </el-input>
        <el-button @click="advancedSearchVisible = true" style="margin-left: 10px;">Advanced</el-button>
        <el-upload
            class="upload-demo"
            action=""
            :http-request="handleImport"
            :show-file-list="false"
            accept=".txt,.md"
            style="display: inline-block; margin-left: 10px;"
        >
            <el-button type="success">Import</el-button>
        </el-upload>
      </div>

      <el-dialog v-model="advancedSearchVisible" title="Advanced Search">
          <el-form :model="searchForm" label-width="100px">
              <el-form-item label="Keyword">
                  <el-input v-model="keyword" />
              </el-form-item>
              <el-form-item label="Date Range">
                  <el-date-picker
                    v-model="searchForm.dateRange"
                    type="daterange"
                    range-separator="to"
                    start-placeholder="Start date"
                    end-placeholder="End date"
                    value-format="YYYY-MM-DD"
                  />
              </el-form-item>
              <el-form-item label="Sort By">
                  <el-select v-model="searchForm.sortField">
                      <el-option label="Updated Time" value="updated_at" />
                      <el-option label="Created Time" value="created_at" />
                      <el-option label="Title" value="title" />
                  </el-select>
                  <el-select v-model="searchForm.sortOrder" style="margin-left: 10px; width: 100px;">
                      <el-option label="Desc" value="desc" />
                      <el-option label="Asc" value="asc" />
                  </el-select>
              </el-form-item>
          </el-form>
          <template #footer>
              <span class="dialog-footer">
                  <el-button @click="advancedSearchVisible = false">Cancel</el-button>
                  <el-button type="primary" @click="handleAdvancedSearch">Search</el-button>
              </span>
          </template>
      </el-dialog>

      <el-table :data="documents" style="width: 100%" v-loading="loading">
        <el-table-column prop="title" label="Title">
            <template #default="scope">
                <el-link type="primary" @click="openDocument(scope.row.id)">{{ scope.row.title }}</el-link>
                <el-tag v-if="scope.row.permissionType" size="small" :type="scope.row.permissionType === 'WRITE' ? 'success' : 'info'" style="margin-left: 10px;">
                    {{ scope.row.permissionType }}
                </el-tag>
            </template>
        </el-table-column>
        <el-table-column prop="updatedAt" label="Last Updated" width="180">
            <template #default="scope">
                {{ formatDate(scope.row.updatedAt) }}
            </template>
        </el-table-column>
        <el-table-column label="Actions" width="180">
          <template #default="scope">
            <el-button size="small" @click="openDocument(scope.row.id)">Edit</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-pagination
        v-if="total > 0"
        background
        layout="prev, pager, next"
        :total="total"
        :page-size="pageSize"
        @current-change="handlePageChange"
        class="pagination"
      />
    </el-main>

    <el-dialog v-model="createDialogVisible" title="Create New Document">
      <el-form :model="createForm">
        <el-form-item label="Title">
          <el-input v-model="createForm.title" />
        </el-form-item>
        <el-form-item label="Type">
            <el-radio-group v-model="createForm.isTemplate">
                <el-radio :label="false">Document</el-radio>
                <el-radio :label="true">Template</el-radio>
            </el-radio-group>
        </el-form-item>
      </el-form>
      <template #footer>
        <span class="dialog-footer">
          <el-button @click="createDialogVisible = false">Cancel</el-button>
          <el-button type="primary" @click="createDocument">Create</el-button>
        </span>
      </template>
    </el-dialog>

    <el-dialog v-model="templateGalleryVisible" title="Template Gallery" width="60%">
        <div v-if="templates.length === 0" style="text-align: center; color: #999;">No templates available</div>
        <el-row :gutter="20">
            <el-col :span="8" v-for="tpl in templates" :key="tpl.id" style="margin-bottom: 20px;">
                <el-card shadow="hover">
                    <template #header>
                        <div class="card-header">
                            <span>{{ tpl.title }}</span>
                        </div>
                    </template>
                    <div style="height: 100px; overflow: hidden; color: #666; font-size: 12px; margin-bottom: 10px;">
                        {{ tpl.content.substring(0, 100) }}...
                    </div>
                    <el-button type="primary" size="small" style="width: 100%" @click="useTemplate(tpl.id)">Use Template</el-button>
                </el-card>
            </el-col>
        </el-row>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive, onMounted, watch } from 'vue'
import { useRouter } from 'vue-router'
import { useUserStore } from '../stores/user'
import axios from '../api/axios'
import { ElMessage } from 'element-plus'
import { ArrowDown, Bell, ChatDotRound } from '@element-plus/icons-vue'

const router = useRouter()
const userStore = useUserStore()

const documents = ref([])
const loading = ref(false)
const total = ref(0)
const currentPage = ref(1)
const pageSize = ref(10)
const keyword = ref('')

const createDialogVisible = ref(false)
const createForm = reactive({
  title: '',
  isTemplate: false
})

const templateGalleryVisible = ref(false)
const templates = ref<any[]>([])

const advancedSearchVisible = ref(false)
const searchForm = reactive({
    dateRange: [],
    sortField: 'updated_at',
    sortOrder: 'desc'
})

const fetchDocuments = async () => {
  loading.value = true
  try {
    const params: any = {
        page: currentPage.value,
        size: pageSize.value,
        keyword: keyword.value,
        sortField: searchForm.sortField,
        sortOrder: searchForm.sortOrder,
        sharedOnly: activeTab.value === 'shared'
    }
    if (searchForm.dateRange && searchForm.dateRange.length === 2) {
        params.startDate = searchForm.dateRange[0]
        params.endDate = searchForm.dateRange[1]
    }

    const res: any = await axios.get('/documents', { params })
    documents.value = res.data.records
    total.value = res.data.total
  } finally {
    loading.value = false
  }
}

const activeTab = ref('my')

const handleTabClick = () => {
    currentPage.value = 1
    // Reset advanced search filters when switching tabs, or keep them?
    // Usually switching tabs implies a context switch, so basic keyword can stay but maybe complex filters reset.
    // But for simplicity, let's just re-fetch.
    fetchDocuments()
}

// Watch for tab change is not strictly needed as we use @tab-click, 
// but to be safe and ensure state consistency:
watch(activeTab, () => {
    // If tab changed programmatically
    currentPage.value = 1
    fetchDocuments()
})

const handleAdvancedSearch = () => {
    currentPage.value = 1
    advancedSearchVisible.value = false
    fetchDocuments()
}

const handlePageChange = (page: number) => {
  currentPage.value = page
  fetchDocuments()
}

const createDocument = async () => {
  if (!createForm.title) return
  const res: any = await axios.post('/documents', { 
      title: createForm.title,
      isTemplate: createForm.isTemplate
  })
  createDialogVisible.value = false
  createForm.title = ''
  createForm.isTemplate = false
  openDocument(res.data.id)
}

const openDocument = (id: number) => {
  router.push(`/editor/${id}`)
}

const openTemplateGallery = async () => {
    templateGalleryVisible.value = true
    const res: any = await axios.get('/documents/templates')
    templates.value = res.data
}

const useTemplate = async (id: number) => {
    try {
        const res: any = await axios.post(`/documents/template/${id}/use`)
        ElMessage.success('Created from template')
        templateGalleryVisible.value = false
        openDocument(res.data.id)
    } catch (e) {
        // handled
    }
}

const handleImport = async (options: any) => {
    const formData = new FormData()
    formData.append('file', options.file)
    try {
        await axios.post('/documents/import', formData, {
            headers: { 'Content-Type': 'multipart/form-data' }
        })
        ElMessage.success('Imported successfully')
        fetchDocuments()
    } catch (e) {
        // error handled by axios
    }
}

const formatDate = (dateStr: string) => {
    return new Date(dateStr).toLocaleString()
}

onMounted(() => {
  userStore.fetchProfile()
  userStore.fetchUnreadCount()
  fetchDocuments()
})
</script>

<style scoped>
.doc-list-container {
  height: 100vh;
}
.header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  border-bottom: 1px solid #dcdfe6;
  padding: 0 20px;
}
.user-info {
    display: flex;
    align-items: center;
    gap: 20px;
}
.nav-btn {
    font-size: 18px;
}
.notification-badge {
    position: absolute;
    top: 15px;
    right: 80px; /* Adjust based on layout */
}
.el-dropdown-link {
    display: flex;
    align-items: center;
    cursor: pointer;
}
.username {
    margin: 0 8px;
    font-weight: 500;
}
.logo {
  font-size: 20px;
  font-weight: bold;
}
.actions {
  margin-bottom: 20px;
  display: flex;
  align-items: center;
}
.search-input {
  width: 300px;
  margin-left: 20px;
}
.pagination {
  margin-top: 20px;
  justify-content: center;
}
</style>
