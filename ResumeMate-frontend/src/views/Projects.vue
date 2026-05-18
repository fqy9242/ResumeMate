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
          <button @click="startEdit(project)"><Icon name="edit" :size="24" /></button>
          <button @click="removeProject(project)"><Icon name="trash" :size="24" /></button>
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
        <button class="primary-button" @click="optimizeProject(project)"><Icon name="sparkle" :size="22" />AI 优化项目描述</button>
      </div>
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
    <button class="add-dashed-card" @click="startCreate">
      <span><Icon name="plus" :size="30" /></span>
      <strong>添加项目经历</strong>
      <p>丰富项目经验，提升匹配成功率</p>
    </button>
  </section>
</template>
<script setup>
import Icon from '../components/Icon.vue'
import { project as fallbackProject } from '../data'
import { api } from '../api'
import { onMounted, ref } from 'vue'

const fallbackProjectWithId = { id: 'fallback-project', ...fallbackProject }
const projects = ref([fallbackProjectWithId])
const showEditor = ref(false)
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
  const loadedProjects = await api.getProjects()
  projects.value = loadedProjects.length ? loadedProjects : [fallbackProjectWithId]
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
  const payload = {
    ...projectForm.value,
    id: projectForm.value.id || `project-${Date.now()}`,
    tags: tagText.value.split(/[,，]/).map((tag) => tag.trim()).filter(Boolean),
    responsibilities: projectForm.value.responsibilities?.length
      ? projectForm.value.responsibilities
      : ['负责核心功能设计与接口开发。'],
    highlights: projectForm.value.highlights?.length ? projectForm.value.highlights : ['沉淀可复用能力，提升后续迭代效率。'],
  }
  await api.saveProject(payload)
  await loadProjects()
  cancelEdit()
}

const optimizeProject = async (project) => {
  const optimized = await api.optimizeProject(project.id)
  projects.value = projects.value.map((item) => (item.id === optimized.id ? optimized : item))
}

const removeProject = async (project) => {
  await api.deleteProject(project.id)
  projects.value = projects.value.filter((item) => item.id !== project.id)
}

onMounted(async () => {
  try {
    await loadProjects()
  } catch (error) {
    console.warn('Failed to load project data', error)
  }
})
</script>
