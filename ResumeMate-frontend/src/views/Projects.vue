<template>
  <section class="page-container">
    <div class="page-heading">
      <h1>项目经历</h1>
      <p>详细描述您的项目经验，使用AI助手优化表达，突出核心贡献。</p>
    </div>
    <article v-for="project in projects" :key="project.id || project.name" class="glass-card project-card">
      <div class="project-head">
        <div>
          <h2>{{ project.name }} <span>{{ project.role }}</span></h2>
          <p><Icon name="calendar" :size="18" />{{ project.period }}</p>
        </div>
        <div class="project-actions">
          <button type="button" title="编辑项目" aria-label="编辑项目" data-tooltip="编辑项目" @click="startEdit(project)"><Icon name="edit" :size="24" /></button>
          <button type="button" title="删除项目" aria-label="删除项目" data-tooltip="删除项目" @click="removeProject(project)"><Icon name="trash" :size="24" /></button>
        </div>
      </div>
      <div class="chip-row">
        <span v-for="tag in project.tags || []" :key="tag" class="blue-chip">{{ tag }}</span>
      </div>
      <div class="project-section">
        <h3>项目描述</h3>
        <p class="boxed-text">{{ project.description }}</p>
      </div>
      <div class="split-grid">
        <div class="project-section">
          <h3>核心职责</h3>
          <ul class="boxed-list">
            <li v-for="item in project.responsibilities || []" :key="item">{{ item }}</li>
          </ul>
        </div>
        <div class="project-section">
          <h3>项目亮点</h3>
          <ul class="boxed-list">
            <li v-for="item in project.highlights || []" :key="item">{{ item }}</li>
          </ul>
        </div>
      </div>
      <div class="project-footer">
        <button type="button" class="primary-button" :disabled="optimizingProjectId === project.id" @click="optimizeProject(project)">
          <span v-if="optimizingProjectId === project.id" class="mini-spinner" aria-hidden="true"></span>
          <Icon v-else name="sparkle" :size="22" />{{ optimizingProjectId === project.id ? '正在优化...' : 'AI 优化项目描述' }}
        </button>
      </div>
    </article>
    <article v-if="projects.length === 0" class="glass-card empty-state">
      <h2>暂无项目经历</h2>
      <p>添加你的真实项目后，这里会用于生成简历和匹配分析。</p>
    </article>
    <article v-if="showEditor" class="glass-card form-card">
      <div class="form-grid">
        <label class="field">
          <span>项目名称</span>
          <input v-model="projectForm.name" placeholder="例如：智能简历系统" />
        </label>
        <label class="field">
          <span>担任角色</span>
          <input v-model="projectForm.role" placeholder="例如：核心开发" />
        </label>
        <label class="field">
          <span>项目周期</span>
          <input v-model="projectForm.period" placeholder="例如：2026.01 - 至今" />
        </label>
        <label class="field">
          <span>技术标签</span>
          <input v-model="tagText" placeholder="用逗号分隔，例如 Spring Boot, Vue 3" />
        </label>
        <label class="field full">
          <span>项目描述</span>
          <textarea v-model="projectForm.description" placeholder="简述项目背景、目标和业务价值"></textarea>
        </label>
      </div>
      <div class="form-actions">
        <button type="button" class="ghost-button" @click="cancelEdit">取消</button>
        <button type="button" class="primary-button" @click="saveProject">保存项目</button>
      </div>
    </article>
    <button type="button" class="add-dashed-card" @click="startCreate">
      <span><Icon name="plus" :size="30" /></span>
      <strong>添加项目经历</strong>
      <p>丰富项目经验，提升匹配成功率</p>
    </button>
    <p v-if="projectMessage" class="save-feedback left">{{ projectMessage }}</p>
  </section>
</template>
<script setup>
import Icon from '../components/Icon.vue'
import { api } from '../api'
import { onMounted, ref } from 'vue'

const projects = ref([])
const showEditor = ref(false)
const optimizingProjectId = ref('')
const projectMessage = ref('')
const tagText = ref('')
const projectForm = ref(emptyProject())

function emptyProject() {
  return {
    id: '',
    name: '',
    role: '',
    period: '',
    tags: [],
    description: '',
    responsibilities: [],
    highlights: [],
  }
}

const loadProjects = async () => {
  projects.value = await api.getProjects()
}

const startCreate = () => {
  projectForm.value = emptyProject()
  tagText.value = ''
  showEditor.value = true
}

const startEdit = (project) => {
  projectForm.value = { ...project }
  tagText.value = (project.tags || []).join(', ')
  showEditor.value = true
}

const cancelEdit = () => {
  showEditor.value = false
  projectForm.value = emptyProject()
  tagText.value = ''
}

const saveProject = async () => {
  if (!projectForm.value.name.trim()) {
    projectMessage.value = '请先填写项目名称。'
    return
  }
  const payload = {
    ...projectForm.value,
    id: projectForm.value.id || `project-${Date.now()}`,
    tags: tagText.value.split(/[,，]/).map((tag) => tag.trim()).filter(Boolean),
    responsibilities: projectForm.value.responsibilities || [],
    highlights: projectForm.value.highlights || [],
  }
  projectMessage.value = '正在保存项目...'
  try {
    await api.saveProject(payload)
    await loadProjects()
    cancelEdit()
    projectMessage.value = '项目已保存。'
  } catch (error) {
    console.warn('Failed to save project', error)
    projectMessage.value = '项目保存失败，请确认后端服务已启动后重试。'
  }
}

const optimizeProject = async (project) => {
  if (optimizingProjectId.value) return
  optimizingProjectId.value = project.id
  projectMessage.value = '正在根据项目资料生成优化内容...'
  try {
    const optimized = await api.optimizeProject(project.id)
    const saved = await api.saveProject(optimized)
    projects.value = projects.value.map((item) => (item.id === saved.id ? saved : item))
    projectMessage.value = '项目描述已优化并保存。'
  } catch (error) {
    console.warn('Failed to optimize project', error)
    projectMessage.value = '项目优化失败，请确认后端服务已启动后重试。'
  } finally {
    optimizingProjectId.value = ''
  }
}

const removeProject = async (project) => {
  if (!project?.id || !window.confirm(`确认删除“${project.name || '未命名项目'}”？`)) {
    return
  }
  try {
    await api.deleteProject(project.id)
    projects.value = projects.value.filter((item) => item.id !== project.id)
    projectMessage.value = '项目已删除。'
  } catch (error) {
    console.warn('Failed to delete project', error)
    projectMessage.value = '项目删除失败，请稍后重试。'
  }
}

onMounted(async () => {
  try {
    await loadProjects()
  } catch (error) {
    console.warn('Failed to load project data', error)
  }
})
</script>
