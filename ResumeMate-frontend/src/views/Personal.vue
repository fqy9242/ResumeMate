<template>
  <section class="page-container">
    <div class="page-heading">
      <h1>个人中心</h1>
      <p>管理您的个人信息、项目经历和技能特长。</p>
    </div>

    <div class="personal-tabs">
      <button
        v-for="tab in tabs"
        :key="tab.key"
        class="tab-button"
        :class="{ active: activeTab === tab.key }"
        type="button"
        @click="activeTab = tab.key"
      >
        <Icon :name="tab.icon" :size="20" />
        <span>{{ tab.label }}</span>
      </button>
    </div>

    <!-- 个人信息 Tab -->
    <div v-if="activeTab === 'profile'" class="two-column-layout">
      <form class="glass-card form-card" @submit.prevent="saveAndContinue">
        <section class="profile-photo-section avatar-profile-section">
          <div class="profile-photo-preview avatar-photo-preview">
            <img v-if="profile.avatarUrl" :src="profile.avatarUrl" alt="账号头像" />
            <span v-else>{{ profileInitial }}</span>
          </div>
          <div class="profile-photo-actions">
            <strong>账号头像</strong>
            <p>{{ avatarMessage || '用于右上角头像和个人中心展示，不参与简历排版。' }}</p>
            <label
              class="outline-button compact photo-upload-trigger"
              :class="{ disabled: avatarUploading }"
              :aria-disabled="avatarUploading"
              role="button"
              tabindex="0"
              @keydown.enter.prevent="selectAvatar"
              @keydown.space.prevent="selectAvatar"
            >
              <Icon name="user" :size="18" />{{ avatarUploading ? '正在上传...' : '上传头像' }}
              <input ref="avatarInput" type="file" accept="image/*" class="hidden-file-input" :disabled="avatarUploading" tabindex="-1" aria-hidden="true" @change="uploadAvatar" />
            </label>
          </div>
        </section>
        <section class="profile-photo-section resume-photo-section">
          <div class="profile-photo-preview">
            <img v-if="profile.photoUrl" :src="profile.photoUrl" alt="个人照片" />
            <span v-else>{{ profileInitial }}</span>
          </div>
          <div class="profile-photo-actions">
            <strong>简历照片</strong>
            <p>{{ photoMessage || '上传后，生成简历时会自动适配头像版布局。' }}</p>
            <label
              class="outline-button compact photo-upload-trigger"
              :class="{ disabled: photoUploading }"
              :aria-disabled="photoUploading"
              role="button"
              tabindex="0"
              @keydown.enter.prevent="selectPhoto"
              @keydown.space.prevent="selectPhoto"
            >
              <Icon name="user" :size="18" />{{ photoUploading ? '正在上传...' : '上传照片' }}
              <input ref="photoInput" type="file" accept="image/*" class="hidden-file-input" :disabled="photoUploading" tabindex="-1" aria-hidden="true" @change="uploadPhoto" />
            </label>
          </div>
        </section>
        <div class="form-grid">
          <label class="field">
            <span>姓名 <b>*</b></span>
            <input v-model="profile.name" placeholder="请输入您的真实姓名" />
          </label>
          <label class="field">
            <span>性别</span>
            <select v-model="profile.gender">
              <option>请选择性别</option>
              <option>男</option>
              <option>女</option>
            </select>
          </label>
          <label class="field">
            <span>出生日期</span>
            <input v-model="profile.birthDate" type="text" placeholder="mm/dd/yyyy" />
          </label>
          <label class="field">
            <span>手机号码 <b>*</b></span>
            <input v-model="profile.phone" placeholder="请输入11位手机号" />
          </label>
          <label class="field full">
            <span>电子邮箱 <b>*</b></span>
            <input v-model="profile.email" placeholder="example@email.com" />
          </label>
          <label class="field">
            <span>最高学历 <b>*</b></span>
            <select v-model="profile.education">
              <option>请选择学历</option>
              <option>本科</option>
              <option>硕士</option>
              <option>博士</option>
              <option>其他</option>
            </select>
          </label>
          <label class="field full">
            <span class="field-title">
              自我介绍
              <button
                type="button"
                class="small-link"
                :disabled="writingIntroduction"
                :aria-busy="writingIntroduction"
                @click="writeIntroduction"
              >
                <span v-if="writingIntroduction" class="mini-spinner" aria-hidden="true"></span>
                <Icon v-else name="edit-note" :size="18" />
                {{ writingIntroduction ? 'AI 正在撰写...' : 'AI 帮我写' }}
              </button>
            </span>
            <textarea v-model="profile.introduction" placeholder="简述您的核心优势、工作态度及职业规划..."></textarea>
            <p v-if="writingMessage" class="ai-writing-feedback" aria-live="polite">{{ writingMessage }}</p>
          </label>
        </div>

        <section class="education-section">
          <div class="section-inline-title">
            <div>
              <h2>教育经历</h2>
              <p>可添加本科、硕士、博士等多段教育经历，生成简历时会按顺序展示。</p>
            </div>
            <button type="button" class="outline-button compact" @click="addEducation">
              <Icon name="plus" :size="18" />添加教育经历
            </button>
          </div>
          <div class="education-list">
            <div v-for="(item, index) in educations" :key="item.id || index" class="education-entry">
              <div class="education-entry-head">
                <strong>教育经历 {{ index + 1 }}</strong>
                <button v-if="educations.length > 1" type="button" class="text-button danger" @click="removeEducation(index)">
                  <Icon name="trash" :size="17" />删除
                </button>
              </div>
              <div class="form-grid">
                <label class="field">
                  <span>毕业院校 <b>*</b></span>
                  <input v-model="item.school" placeholder="请输入学校全称" />
                </label>
                <label class="field">
                  <span>所学专业 <b>*</b></span>
                  <input v-model="item.major" placeholder="请输入专业名称" />
                </label>
                <label class="field">
                  <span>学历/学位</span>
                  <input v-model="item.degree" placeholder="例如：本科、硕士" />
                </label>
                <label class="field">
                  <span>入学时间</span>
                  <input v-model="item.startDate" placeholder="例如：2020.09" />
                </label>
                <label class="field">
                  <span>毕业时间</span>
                  <input v-model="item.endDate" placeholder="例如：2024.06" />
                </label>
                <label class="field full">
                  <span>教育经历补充</span>
                  <textarea v-model="item.description" placeholder="可填写主修课程、获奖、校园项目等..."></textarea>
                </label>
              </div>
            </div>
          </div>
        </section>

        <div class="form-actions">
          <button type="button" class="ghost-button" :disabled="saving || writingIntroduction" @click="cancelProfileEdits">取消</button>
          <button type="submit" class="primary-button" :disabled="saving">
            {{ saving ? '正在保存...' : '保存个人信息' }}
          </button>
        </div>
        <p v-if="saveMessage" class="save-feedback">{{ saveMessage }}</p>
      </form>

      <aside class="insight-column">
        <section class="ai-card gradient-card">
          <div class="ai-card-title">
            <span class="tone-badge tone-blue"><Icon name="robot" :size="24" /></span>
            <h2>AI 洞察与建议</h2>
          </div>
          <div class="mini-panel">
            <h3><Icon name="lightbulb" :size="18" />填写策略</h3>
            <p>{{ primaryInsight }}</p>
          </div>
          <div class="mini-panel">
            <h3><Icon name="edit-note" :size="18" />话术参考</h3>
            <ul>
              <li v-for="tip in diagnosisTips" :key="tip">{{ tip }}</li>
            </ul>
          </div>
          <p v-if="diagnosisMessage" class="diagnosis-feedback">{{ diagnosisMessage }}</p>
          <button type="button" class="outline-button wide" :disabled="diagnosing" @click="diagnoseProfile">
            <Icon name="magic" :size="20" />{{ diagnosing ? '正在诊断...' : 'AI 一键诊断当前填写内容' }}
          </button>
        </section>
        <section class="glass-card progress-card">
          <div class="card-line">
            <strong>资料完整度</strong>
            <b>{{ completionPercent }}%</b>
          </div>
          <div class="meter-track"><span :style="{ width: `${completionPercent}%` }"></span></div>
          <p>{{ completionText }}</p>
        </section>
      </aside>
    </div>

    <!-- 项目经验 Tab -->
    <div v-if="activeTab === 'projects'">
      <article v-for="project in projects" :key="project.id || project.name" class="glass-card project-card">
        <div class="project-head">
          <div>
            <h2>{{ project.name }} <span>{{ project.role }}</span></h2>
            <p><Icon name="calendar" :size="18" />{{ project.period }}</p>
          </div>
          <div class="project-actions">
            <button type="button" title="编辑项目" aria-label="编辑项目" data-tooltip="编辑项目" @click="startEditProject(project)"><Icon name="edit" :size="24" /></button>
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
      <article v-if="showProjectEditor" class="glass-card form-card">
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
          <button type="button" class="ghost-button" @click="cancelEditProject">取消</button>
          <button type="button" class="primary-button" @click="saveProject">保存项目</button>
        </div>
      </article>
      <button type="button" class="add-dashed-card" @click="startCreateProject">
        <span><Icon name="plus" :size="30" /></span>
        <strong>添加项目经历</strong>
        <p>丰富项目经验，提升匹配成功率</p>
      </button>
      <p v-if="projectMessage" class="save-feedback left">{{ projectMessage }}</p>
    </div>

    <!-- 技能特长 Tab -->
    <div v-if="activeTab === 'skills'">
      <div class="page-heading horizontal">
        <div></div>
        <button type="button" class="outline-button" :disabled="extractingSkills" @click="extractSkills">
          <span v-if="extractingSkills" class="mini-spinner" aria-hidden="true"></span>
          <Icon v-else name="sparkle" :size="18" />{{ extractingSkills ? '正在提取...' : 'AI 技能提取' }}
        </button>
      </div>
      <div class="skills-layout">
        <aside class="skill-editor">
          <section class="glass-card add-skill-card">
            <h2><Icon name="plus" :size="26" />添加新技能</h2>
            <label class="field">
              <span>技能名称</span>
              <input v-model="skillForm.name" placeholder="例如：React, Python, 数据分析" />
            </label>
            <label class="field">
              <span>分类</span>
              <select v-model="skillForm.category">
                <option>选择分类</option>
                <option>前端开发</option>
                <option>后端开发</option>
                <option>数据库</option>
                <option>DevOps / 部署</option>
                <option>UI/UX 设计</option>
                <option>项目管理</option>
                <option>其他</option>
              </select>
            </label>
            <div class="skill-slider">
              <div class="card-line"><span>熟练度评估</span><b>{{ skillLevel }} ({{ skillForm.percent }}%)</b></div>
              <input v-model.number="skillForm.percent" type="range" min="0" max="100" />
              <div class="slider-labels"><span>了解</span><span>熟悉</span><span>掌握</span><span>精通</span></div>
            </div>
            <button type="button" class="primary-button block" @click="saveSkill"><Icon name="save" :size="22" />保存技能</button>
          </section>
          <section class="ai-suggestion">
            <h3><Icon name="lightbulb" :size="22" />AI 建议</h3>
            <p>根据您的目标岗位，建议补充以下热门技能：</p>
            <div class="chip-row">
              <button v-for="skill in extractedSkills" :key="skill.name" type="button" class="pill-button" @click="applyExtractedSkill(skill)">
                <Icon name="plus" :size="16" />{{ skill.name }}
              </button>
            </div>
            <p v-if="extractedSkills.length === 0" class="empty-note">暂无可提取技能，请先补充真实岗位或简历内容。</p>
          </section>
        </aside>
        <section class="skill-groups">
          <article v-for="group in skillGroups" :key="group.title" class="glass-card skill-group-card">
            <div class="skill-group-head">
              <h2><Icon :name="group.icon" :size="28" />{{ group.title }}</h2>
              <span>{{ group.count }}</span>
            </div>
            <div v-for="skill in group.skills" :key="skill.name" class="skill-row">
              <div class="card-line">
                <strong>{{ skill.name }}</strong>
                <span>{{ skill.level }}</span>
              </div>
              <div class="meter-track"><span :style="progressStyle(skill.percent)"></span></div>
            </div>
          </article>
          <article v-if="skillGroups.length === 0" class="glass-card empty-state">
            <h2>暂无技能信息</h2>
            <p>保存真实技能后，会同步用于简历生成和岗位匹配。</p>
          </article>
        </section>
      </div>
      <p v-if="skillMessage" class="save-feedback left">{{ skillMessage }}</p>
    </div>

    <Points v-if="activeTab === 'points'" />
  </section>
</template>

<script setup>
import Icon from '../components/Icon.vue'
import Points from './Points.vue'
import { api } from '../api'
import { computed, onMounted, ref } from 'vue'
import { useRoute } from 'vue-router'

const route = useRoute()
const activeTab = ref(route.query.tab === 'points' ? 'points' : 'profile')

const tabs = [
  { key: 'profile', label: '个人信息', icon: 'user' },
  { key: 'projects', label: '项目经验', icon: 'project' },
  { key: 'skills', label: '技能特长', icon: 'brain' },
  { key: 'points', label: '积分中心', icon: 'medal' },
]

// 个人信息相关
const saving = ref(false)
const saveMessage = ref('')
const writingIntroduction = ref(false)
const writingMessage = ref('')
const diagnosing = ref(false)
const diagnosisMessage = ref('')
const avatarUploading = ref(false)
const avatarMessage = ref('')
const avatarInput = ref(null)
const photoUploading = ref(false)
const photoMessage = ref('')
const photoInput = ref(null)
const primaryInsight = ref('在"自我介绍"部分，建议您重点突出专业优势、代表项目和量化成果。')
const diagnosisTips = ref([
  '具备扎实的专业理论基础，并能结合业务场景落地。',
  '曾主导完成核心项目，推动效率、性能或转化指标提升。',
  '生成简历时再填写本次投递职位，系统会按岗位调整表达重点。',
])
const profile = ref({
  name: '',
  gender: '请选择性别',
  birthDate: '',
  phone: '',
  email: '',
  education: '请选择学历',
  targetRole: '',
  introduction: '',
  photoUrl: '',
  photoStorageType: '',
  photoStorageKey: '',
  photoContentType: '',
  avatarUrl: '',
  avatarStorageType: '',
  avatarStorageKey: '',
  avatarContentType: '',
})
const educations = ref([emptyEducation()])
const savedProfileSnapshot = ref(null)
const savedEducationSnapshot = ref([])

const requiredFields = [
  ['name', '姓名'],
  ['phone', '手机号码'],
  ['email', '电子邮箱'],
  ['education', '最高学历'],
  ['introduction', '自我介绍'],
]

const hasUsefulValue = (key) => {
  const value = profile.value[key]
  if (!value || !String(value).trim()) {
    return false
  }
  return !String(value).startsWith('请选择')
}

const completionPercent = computed(() => {
  const completed = requiredFields.filter(([key]) => hasUsefulValue(key)).length
  return Math.round((completed / requiredFields.length) * 100)
})

const completionText = computed(() => {
  if (completionPercent.value >= 90) {
    return '基础信息完整，可以进入项目经历和技能补充。'
  }
  if (completionPercent.value >= 60) {
    return '继续补齐联系方式和自我介绍，可提升简历内容质量。'
  }
  return '先补齐必填基础信息，AI 才能给出更准确的建议。'
})

const profileInitial = computed(() => (profile.value.name || '照').trim().slice(0, 1))

const notifyProfileUpdated = () => {
  window.dispatchEvent(new CustomEvent('resumemate:profile-updated'))
}

const cloneValue = (value) => {
  if (value === null || value === undefined) {
    return value
  }
  return JSON.parse(JSON.stringify(value))
}

const snapshotProfile = () => {
  savedProfileSnapshot.value = cloneValue(profile.value)
  savedEducationSnapshot.value = cloneValue(educations.value)
}

const cancelProfileEdits = () => {
  if (savedProfileSnapshot.value) {
    profile.value = cloneValue(savedProfileSnapshot.value)
  }
  if (savedEducationSnapshot.value.length) {
    educations.value = cloneValue(savedEducationSnapshot.value)
  }
  writingMessage.value = ''
  saveMessage.value = '未保存的个人信息修改已撤销。'
}

function emptyEducation() {
  return {
    id: `education-${Date.now()}-${Math.random().toString(16).slice(2)}`,
    school: '',
    major: '',
    degree: '',
    startDate: '',
    endDate: '',
    description: '',
  }
}

const normalizeEducationList = (value) => {
  const values = Array.isArray(value) ? value : value ? [value] : []
  const normalized = values.filter(Boolean).map((item) => {
    const fallback = emptyEducation()
    return {
      ...fallback,
      ...item,
      id: item.id || fallback.id,
    }
  })
  return normalized.length ? normalized : [emptyEducation()]
}

const addEducation = () => {
  educations.value.push(emptyEducation())
}

const removeEducation = (index) => {
  if (educations.value.length <= 1) {
    educations.value = [emptyEducation()]
    return
  }
  educations.value.splice(index, 1)
}

const selectAvatar = () => {
  if (avatarUploading.value) {
    return
  }
  avatarInput.value?.click()
}

const uploadAvatar = async (event) => {
  const file = event.target.files?.[0]
  if (!file || avatarUploading.value) {
    return
  }

  avatarUploading.value = true
  avatarMessage.value = '正在上传头像...'
  try {
    const uploadedProfile = await api.uploadProfileAvatar(file)
    profile.value = {
      ...uploadedProfile,
      ...profile.value,
      avatarUrl: uploadedProfile.avatarUrl,
      avatarStorageType: uploadedProfile.avatarStorageType,
      avatarStorageKey: uploadedProfile.avatarStorageKey,
      avatarContentType: uploadedProfile.avatarContentType,
    }
    savedProfileSnapshot.value = {
      ...(savedProfileSnapshot.value || {}),
      ...uploadedProfile,
    }
    avatarMessage.value = '头像已保存。'
    notifyProfileUpdated()
  } catch (error) {
    console.warn('Failed to upload profile avatar', error)
    avatarMessage.value = '头像上传失败，请确认后端服务已启动后重试。'
  } finally {
    avatarUploading.value = false
    event.target.value = ''
  }
}

const selectPhoto = () => {
  if (photoUploading.value) {
    return
  }
  photoInput.value?.click()
}

const uploadPhoto = async (event) => {
  const file = event.target.files?.[0]
  if (!file || photoUploading.value) {
    return
  }

  photoUploading.value = true
  photoMessage.value = '正在上传照片...'
  try {
    const uploadedProfile = await api.uploadProfilePhoto(file)
    profile.value = {
      ...uploadedProfile,
      ...profile.value,
      photoUrl: uploadedProfile.photoUrl,
      photoStorageType: uploadedProfile.photoStorageType,
      photoStorageKey: uploadedProfile.photoStorageKey,
      photoContentType: uploadedProfile.photoContentType,
    }
    savedProfileSnapshot.value = {
      ...(savedProfileSnapshot.value || {}),
      ...uploadedProfile,
    }
    photoMessage.value = '照片已保存。'
    notifyProfileUpdated()
  } catch (error) {
    console.warn('Failed to upload profile photo', error)
    photoMessage.value = '照片上传失败，请确认后端服务已启动后重试。'
  } finally {
    photoUploading.value = false
    event.target.value = ''
  }
}

const writeIntroduction = async () => {
  if (writingIntroduction.value) {
    return
  }

  writingIntroduction.value = true
  writingMessage.value = '正在根据当前资料撰写自我介绍...'
  try {
    const result = await api.writeProfileIntroduction({ profile: profile.value })
    if (!result?.introduction) {
      throw new Error('AI没有返回有效的自我介绍')
    }
    profile.value = await api.saveProfile({
      ...profile.value,
      introduction: result.introduction,
    })
    savedProfileSnapshot.value = cloneValue(profile.value)
    writingMessage.value = `${result.source || 'AI'}，自我介绍已生成并保存。`
    notifyProfileUpdated()
  } catch (error) {
    console.warn('Failed to write profile introduction', error)
    writingMessage.value = '生成失败，请确认后端服务已启动并重试。'
  } finally {
    writingIntroduction.value = false
  }
}

const diagnoseProfile = async () => {
  if (diagnosing.value) {
    return
  }

  diagnosing.value = true
  diagnosisMessage.value = '正在分析当前填写内容...'
  try {
    profile.value = await api.saveProfile(profile.value)
    snapshotProfile()
    notifyProfileUpdated()
    const diagnosis = await api.diagnoseProfile({ profile: profile.value })
    primaryInsight.value = diagnosis.headline
    diagnosisTips.value = diagnosis.tips?.length ? diagnosis.tips : diagnosisTips.value
    diagnosisMessage.value = `${diagnosis.source}，当前填写内容已保存。`
  } catch (error) {
    console.warn('Failed to diagnose profile', error)
    diagnosisMessage.value = '诊断失败，请确认后端服务已启动后重试。'
  } finally {
    diagnosing.value = false
  }
}

const saveAndContinue = async () => {
  if (saving.value) {
    return
  }

  saving.value = true
  saveMessage.value = '正在保存个人信息...'
  try {
    profile.value = await api.saveProfile(profile.value)
    educations.value = normalizeEducationList(await api.saveEducation(educations.value))
    snapshotProfile()
    saveMessage.value = '保存成功！'
    notifyProfileUpdated()
  } catch (error) {
    console.warn('Failed to save profile', error)
    saveMessage.value = '保存失败，请确认后端服务已启动后重试。'
  } finally {
    saving.value = false
  }
}

// 项目经验相关
const projects = ref([])
const showProjectEditor = ref(false)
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

const startCreateProject = () => {
  projectForm.value = emptyProject()
  tagText.value = ''
  showProjectEditor.value = true
}

const startEditProject = (project) => {
  projectForm.value = { ...project }
  tagText.value = (project.tags || []).join(', ')
  showProjectEditor.value = true
}

const cancelEditProject = () => {
  showProjectEditor.value = false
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
    cancelEditProject()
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

// 技能特长相关
const skillGroups = ref([])
const extractedSkills = ref([])
const extractingSkills = ref(false)
const skillMessage = ref('')
const skillForm = ref({
  category: '选择分类',
  name: '',
  level: '精通',
  percent: 85,
})

const progressStyle = (value) => ({ width: `${value}%` })
const skillLevel = computed(() => {
  if (skillForm.value.percent >= 85) return '精通'
  if (skillForm.value.percent >= 70) return '熟练'
  if (skillForm.value.percent >= 50) return '掌握'
  return '熟悉'
})

const skillCategoryOf = (name) => {
  const value = String(name || '').toLowerCase()
  if (['vue', 'react', 'javascript', 'typescript', 'html', 'css', '前端'].some((item) => value.includes(item))) return '前端开发'
  if (['mysql', 'postgresql', 'mongodb', 'redis', 'sql', '数据库'].some((item) => value.includes(item))) return '数据库'
  if (['docker', 'kubernetes', 'linux', 'devops', '部署', '运维'].some((item) => value.includes(item))) return 'DevOps / 部署'
  if (['python', 'java', 'spring', 'go', 'c++', 'node', '后端', '微服务'].some((item) => value.includes(item))) return '后端开发'
  return '其他'
}

const loadSkills = async () => {
  skillGroups.value = await api.getSkills()
}

const saveSkill = async () => {
  if (!skillForm.value.name.trim()) {
    skillMessage.value = '请先填写技能名称。'
    return
  }
  try {
    skillGroups.value = await api.saveSkill({
      ...skillForm.value,
      category: skillForm.value.category === '选择分类' ? skillCategoryOf(skillForm.value.name) : skillForm.value.category,
      level: skillLevel.value,
    })
    skillForm.value.name = ''
    skillMessage.value = '技能已保存。'
  } catch (error) {
    console.warn('Failed to save skill', error)
    skillMessage.value = '技能保存失败，请稍后重试。'
  }
}

const extractSkills = async () => {
  if (extractingSkills.value) return
  extractingSkills.value = true
  skillMessage.value = '正在读取当前简历内容...'
  try {
    extractedSkills.value = await api.extractSkills({ targetRole: '' })
    skillMessage.value = extractedSkills.value.length ? '已提取真实简历中的技能，可点击添加。' : '当前简历中暂未发现可提取的技能。'
  } catch (error) {
    console.warn('Failed to extract skills', error)
    skillMessage.value = '技能提取失败，请确认后端服务已启动后重试。'
  } finally {
    extractingSkills.value = false
  }
}

const applyExtractedSkill = async (skill) => {
  try {
    skillGroups.value = await api.saveSkill({
      category: skillCategoryOf(skill.name),
      name: skill.name,
      level: skill.level,
      percent: skill.percent,
    })
    skillMessage.value = `${skill.name} 已添加到技能列表。`
  } catch (error) {
    console.warn('Failed to apply extracted skill', error)
    skillMessage.value = '技能添加失败，请稍后重试。'
  }
}

onMounted(async () => {
  try {
    const [profileData, educationData] = await Promise.all([api.getProfile(), api.getEducation()])
    profile.value = {
      ...profile.value,
      ...profileData,
      gender: profileData?.gender || '请选择性别',
      education: profileData?.education || '请选择学历',
    }
    educations.value = normalizeEducationList(educationData)
    snapshotProfile()
  } catch (error) {
    console.warn('Failed to load profile', error)
  }

  try {
    await loadProjects()
  } catch (error) {
    console.warn('Failed to load project data', error)
  }

  try {
    await loadSkills()
  } catch (error) {
    console.warn('Failed to load skills', error)
  }
})
</script>

<style scoped>
.personal-tabs {
  display: flex;
  gap: 8px;
  margin-bottom: 24px;
  padding: 6px;
  background: rgba(247, 249, 251, 0.82);
  border-radius: 14px;
  border: 1px solid rgba(194, 198, 216, 0.9);
}

.tab-button {
  flex: 1;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  padding: 14px 20px;
  border-radius: 10px;
  font-size: 15px;
  font-weight: 600;
  color: #64748b;
  background: transparent;
  transition: all 0.2s ease;
}

.tab-button:hover {
  color: #1e293b;
  background: rgba(224, 227, 229, 0.55);
}

.tab-button.active {
  color: #fff;
  background: #0066ff;
  box-shadow: 0 4px 12px rgba(0, 80, 203, 0.2);
}

.section-inline-title {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  margin-bottom: 18px;
}

.section-inline-title h2 {
  margin: 0 0 6px;
}

.section-inline-title p {
  margin: 0;
}

.education-list {
  display: grid;
  gap: 18px;
}

.education-entry {
  padding-top: 18px;
  border-top: 1px solid rgba(194, 198, 216, 0.72);
}

.education-entry:first-child {
  padding-top: 0;
  border-top: 0;
}

.education-entry-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 14px;
  color: #1e293b;
}

.text-button.danger {
  color: #dc2626;
}

.photo-upload-trigger {
  cursor: pointer;
}

.avatar-profile-section {
  grid-template-columns: 88px minmax(0, 1fr);
  margin-bottom: 24px;
  padding-bottom: 24px;
}

.avatar-photo-preview {
  width: 88px;
  height: 88px;
  border-radius: 999px;
  font-size: 34px;
}

.resume-photo-section {
  margin-top: 0;
}

@media (max-width: 760px) {
  .section-inline-title {
    display: grid;
  }
}
</style>
