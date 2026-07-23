export const navItems = [
  { route: 'jd', label: 'JD分析', icon: 'clipboard-search' },
  { route: 'resumes', label: '我的简历', icon: 'document' },
  { route: 'community', label: '简历社区', icon: 'group' },
  { route: 'match', label: '匹配分析', icon: 'chart' },
  { route: 'optimize', label: '优化建议', icon: 'sync' },
  { route: 'history', label: '历史记录', icon: 'history' },
]

export const dashboardStats = [
]

export const quickActions = [
  { title: '填写个人信息', desc: '完善基础信息，奠定简历基石', icon: 'user', route: 'personal' },
  { title: '维护项目经历', desc: '结构化记录核心工作与项目成果', icon: 'work', route: 'projects' },
  { title: '填写技能信息', desc: '盘点专业技能，建立个人能力标签', icon: 'brain', route: 'skills' },
  { title: '岗位 JD 分析', desc: 'AI 深度解析目标职位核心诉求', icon: 'clipboard-search', route: 'jd' },
  { title: 'AI一键分析', desc: '分析当前填写内容并生成优化建议', icon: 'sparkle', route: 'analyze-current', featured: true },
  { title: '岗位匹配分析', desc: '量化评估你的简历与JD的契合度', icon: 'radar', route: 'match' },
  { title: '简历优化建议', desc: '获取 AI 专家级内容润色与结构建议', icon: 'sync', route: 'optimize' },
  { title: '我的简历', desc: '查看、下载和管理已生成简历', icon: 'document', route: 'resumes' },
]

export const project = {
  id: '',
  name: '',
  role: '',
  period: '',
  tags: [],
  description: '',
  responsibilities: [],
  highlights: [],
}

export const skillGroups = [
]

export const templates = [
  {
    title: '简洁模板',
    desc: '排版清晰，重点突出，适用于大多数传统行业与日常求职。',
    icon: 'document',
    active: true,
  },
  {
    title: '技术岗模板',
    desc: '使用 LapisCV Markdown 模板，适合技术岗位投递。',
    icon: 'code',
  },
  {
    title: '应届生模板',
    desc: '侧重校园经历、获奖情况与学术研究，弥补工作经验不足。',
    icon: 'school',
  },
]

export const resumePreview = {
  name: '',
  title: '',
  contacts: [],
  summary: '',
  skills: [],
  projects: [],
  work: [],
  photoUrl: '',
  photoStorageKey: '',
  education: {
    school: '',
    major: '',
    period: '',
  },
}

export const exportResume = {
  name: '',
  title: '',
  contacts: [],
  summary: '',
  work: [],
  projects: [],
  skills: [],
  photoUrl: '',
  photoStorageKey: '',
  education: {
    school: '',
    major: '',
    period: '',
  },
}

export const matchMetrics = [
]

export const optimizeSuggestions = [
]

export const historyRecords = [
]

export const jdKeywords = []

export const jdSkills = [
]

export const jdBonus = []
