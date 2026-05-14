export const navItems = [
  { route: 'personal', label: '个人信息', icon: 'user' },
  { route: 'projects', label: '项目经验', icon: 'project' },
  { route: 'skills', label: '技能特长', icon: 'brain' },
  { route: 'jd', label: 'JD分析', icon: 'clipboard-search' },
  { route: 'generate', label: '简历生成', icon: 'sparkle' },
  { route: 'match', label: '匹配分析', icon: 'chart' },
  { route: 'optimize', label: '优化建议', icon: 'sync' },
  { route: 'history', label: '历史记录', icon: 'history' },
]

export const dashboardStats = [
  { label: '简历生成次数', value: '12', unit: '次', icon: 'file-copy', tone: 'blue' },
  { label: '平均匹配得分', value: '86', unit: '分', icon: 'chart', tone: 'cyan' },
  { label: '已投递岗位', value: '5', unit: '个', icon: 'send', tone: 'orange' },
]

export const quickActions = [
  { title: '填写个人信息', desc: '完善基础信息，奠定简历基石', icon: 'user', route: 'personal' },
  { title: '维护项目经历', desc: '结构化记录核心工作与项目成果', icon: 'work', route: 'projects' },
  { title: '填写技能信息', desc: '盘点专业技能，建立个人能力标签', icon: 'brain', route: 'skills' },
  { title: '岗位 JD 分析', desc: 'AI 深度解析目标职位核心诉求', icon: 'clipboard-search', route: 'jd' },
  { title: '智能生成简历', desc: '一键生成定制化、高转化率简历', icon: 'sparkle', route: 'generate', featured: true },
  { title: '岗位匹配分析', desc: '量化评估你的简历与JD的契合度', icon: 'radar', route: 'match' },
  { title: '简历优化建议', desc: '获取 AI 专家级内容润色与结构建议', icon: 'sync', route: 'optimize' },
  { title: '简历导出', desc: '支持高清 PDF 格式，随时准备投递', icon: 'download', route: 'preview' },
]

export const project = {
  name: '企业级智能客服中台',
  role: '核心研发工程师',
  period: '2022.08 - 2023.12',
  tags: ['Spring Boot', 'Vue 3', 'Redis', 'NLP'],
  description:
    '面向大型电商平台的智能客服中台系统，旨在通过自然语言处理技术降低人工客服成本，提升工单处理效率。系统支持多渠道接入、意图识别、自动化多轮对话及智能路由分发。',
  responsibilities: [
    '主导对话引擎后端的架构设计与核心业务逻辑开发。',
    '对接第三方NLP服务，优化意图识别缓存策略。',
    '设计并实现基于WebSocket的客服工作台实时通讯模块。',
  ],
  highlights: [
    '系统上线后首月即拦截超过45%的基础咨询问题。',
    '通过Redis缓存优化，将核心对话接口响应时间从200ms降至50ms以内。',
    '架构支持日均百万级会话并发，平稳度过双十一大促。',
  ],
}

export const skillGroups = [
  {
    title: '前端开发',
    icon: 'code',
    count: '4 项技能',
    skills: [
      { name: 'Vue.js', level: '精通', percent: 90 },
      { name: 'React', level: '熟练', percent: 75 },
      { name: 'Tailwind CSS', level: '精通', percent: 85 },
    ],
  },
  {
    title: '后端开发',
    icon: 'server',
    count: '2 项技能',
    skills: [
      { name: 'Node.js', level: '掌握', percent: 65 },
      { name: 'Python', level: '熟悉', percent: 40 },
    ],
  },
  {
    title: '数据库',
    icon: 'database',
    count: '1 项技能',
    skills: [{ name: 'MySQL', level: '掌握', percent: 70 }],
  },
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
    desc: '弱化花哨设计，强化专业技能栈与开源项目展示，紧凑度高。',
    icon: 'code',
  },
  {
    title: '应届生模板',
    desc: '侧重校园经历、获奖情况与学术研究，弥补工作经验不足。',
    icon: 'school',
  },
]

export const resumePreview = {
  name: '李明博',
  title: '高级前端开发工程师',
  contacts: ['+86 138-0000-0000', 'limingbo@example.com', '上海市, 浦东新区', 'github.com/limingbo'],
  summary:
    '5年大型互联网公司前端开发经验，专注于高性能 Web 应用构建与前端架构设计。熟练掌握 React 生态及底层原理，主导过多个千万级日活业务的核心模块开发，显著提升页面首屏加载速度及交互流畅度。具备优秀的跨部门沟通协调能力与团队技术攻坚经验。',
  skills: ['React / Next.js', 'TypeScript', 'Vue 3 生态', '前端性能优化 (精通)', 'Node.js (BFF层)', 'Webpack / Vite', '微前端架构'],
  projects: [
    {
      name: '企业级智能中后台系统构建',
      role: '前端架构师 / 核心开发',
      period: '2022.05 - 至今',
      bullets: [
        '基于 React + TypeScript + Vite 从零搭建大型微前端架构体系，接入十余个子业务系统。',
        '设计并实现了一套高可用的通用组件库，提升全团队开发效率约 40%。',
        '主导性能优化专项，通过路由懒加载、Tree-shaking及服务端渲染(SSR)改造，将核心页面首屏时间降低至 800ms 内。',
      ],
    },
    {
      name: '高并发电商大促活动场馆',
      role: '高级前端开发',
      period: '2020.10 - 2022.04',
      bullets: ['负责双十一、618等S级大促活动主会场的前端开发与稳定性保障。', '实现复杂动效的流畅降级方案，保障在低端机型上的可用性。'],
    },
  ],
  education: {
    school: '上海交通大学',
    major: '计算机科学与技术 · 本科',
    period: '2014.09 - 2018.06',
  },
}

export const exportResume = {
  name: '林晓明',
  title: '高级产品经理 / AI应用方向',
  contacts: ['linxiaoming@example.com', '+86 138 0000 0000', '北京市朝阳区', 'github.com/linxm'],
  summary:
    '拥有6年互联网产品经验，深耕AI工具与SaaS平台领域。具备卓越的产品架构能力与业务闭环思维，曾主导两款千万级用户产品的从0到1孵化。精通大语言模型（LLM）应用场景落地，擅长通过数据驱动优化用户体验。在跨团队协同与项目推进方面表现出色，致力于将前沿技术转化为实际商业价值。',
  work: [
    {
      company: '北京星火智创科技有限公司',
      period: '2021.05 - 至今',
      role: '高级产品经理 - AI应用部',
      bullets: [
        '负责公司核心AI写作助手产品的全生命周期管理，带领15人跨职能团队完成产品迭代。',
        '设计并落地基于LLM的智能文档生成引擎，使内容生成效率提升300%，用户留存率提高25%。',
        '建立完善的数据指标体系，通过A/B测试优化核心转化漏斗，实现付费转化率环比增长15%。',
      ],
    },
    {
      company: '云端视界网络科技有限公司',
      period: '2018.07 - 2021.04',
      role: '产品经理 - SaaS平台',
      bullets: ['主导企业级SaaS协作平台的架构梳理与重构，完成模块化改造。', '深入调研B端客户需求，输出产品PRD和原型，推动研发按期交付。'],
    },
  ],
  education: {
    school: '北京邮电大学',
    major: '计算机科学与技术 / 本科',
    period: '2014.09 - 2018.06',
  },
  skills: ['产品架构设计', 'LLM应用落地', '数据分析 (SQL/Python)', 'Axure / Figma', '敏捷开发管理', '商业化策略'],
}

export const matchMetrics = [
  { label: '技能匹配度', value: 85, icon: 'code', tone: 'cyan' },
  { label: '项目匹配度', value: 78, icon: 'folder', tone: 'blue' },
  { label: '关键词覆盖率', value: 90, icon: 'file-search', tone: 'orange' },
]

export const optimizeSuggestions = [
  {
    tag: '语言表达',
    icon: 'edit-note',
    tone: 'cyan',
    desc: '原描述过于口语化，缺乏具体成果和数据支撑。优化后使用了更专业的动词，并补充了量化指标，更具职业说服力。',
    original: '负责前端开发，做了很多页面，优化了速度。',
    optimized: '主导核心业务的前端架构与开发，通过懒加载与资源分包策略，提升页面加载性能 30%，显著优化用户体验。',
  },
  {
    tag: '亮点增强',
    icon: 'star',
    tone: 'peach',
    desc: '未凸显在团队协作和工具提效方面的贡献。优化后补充了组件封装的成果，突出了技术栈的深度和对团队的业务价值。',
    original: '用 React 做了后台管理系统，和后端对接口。',
    optimized: '基于 React 生态从零搭建企业级后台管理系统，抽象并封装 20+ 个通用业务组件，推动团队开发效率提升 40%。',
  },
  {
    tag: '逻辑重构',
    icon: 'tree',
    tone: 'blue',
    desc: '技能排列杂乱无章。将硬技能（技术栈）与软技能（综合素质）进行结构化分类，层次更清晰，便于 HR 快速扫描关键信息。',
    original: '熟悉 Java，了解数据库，还有沟通能力比较强。',
    optimized: '技术技能：熟练掌握 Java 核心原理及 SpringBoot 等常用框架；精通 MySQL 数据库设计与性能优化。综合能力：具备出色的跨部门沟通与复杂项目协调能力。',
  },
]

export const historyRecords = [
  {
    name: '高级前端工程师_20231025.pdf',
    version: 'V2.4 • 智能优化版',
    target: '高级前端开发 (字节跳动)',
    score: 92,
    status: '已导出',
    time: '2023-10-25 14:30',
    icon: 'document',
    tone: 'blue',
  },
  {
    name: '全栈工程师_通用版.pdf',
    version: 'V1.0 • 基础模板',
    target: '全栈工程师 (腾讯)',
    score: 75,
    status: '已导出',
    time: '2023-10-24 09:15',
    icon: 'document',
    tone: 'gray',
  },
  {
    name: '产品经理_跨行尝试.pdf',
    version: 'V1.1 • 草稿未完成',
    target: '高级产品经理 (阿里)',
    score: 45,
    status: '草稿',
    time: '2023-10-20 18:00',
    icon: 'edit-file',
    tone: 'red',
  },
  {
    name: 'Web开发专家_海外岗.pdf',
    version: 'V3.0 • 英文版',
    target: 'Senior Web Developer (Google)',
    score: 88,
    status: '已导出',
    time: '2023-10-18 10:45',
    icon: 'document',
    tone: 'blue',
  },
]

export const jdKeywords = ['前端架构', '性能优化', 'React/Vue', '工程化', 'Node.js', '团队协作']

export const jdSkills = [
  { label: '精通 React/Vue 及底层原理', priority: '必须', percent: 100 },
  { label: '复杂应用架构设计经验', priority: '必须', percent: 92 },
  { label: '前端工程化体系建设 (Webpack/Vite)', priority: '重要', percent: 82 },
]

export const jdBonus = ['开源社区活跃贡献者', '熟悉服务端语言 (Node.js/Go等)', '具备团队管理经验 (3人以上)', '良好的英语读写能力']
