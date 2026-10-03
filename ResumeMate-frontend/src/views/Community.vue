<template>
  <section class="page-container community-page">
    <div class="page-heading community-heading">
      <div>
        <h1>简历社区</h1>
        <p>浏览公开简历，按岗位、模板、来源和热度快速筛选。</p>
      </div>
      <span class="soft-chip">{{ filteredResumes.length }} / {{ resumes.length }} 份</span>
    </div>

    <section class="glass-card community-toolbar" aria-label="社区简历筛选">
      <label class="community-search-field">
        <Icon name="search" :size="20" />
        <input v-model.trim="searchText" type="search" placeholder="搜索简历名称、岗位、作者、技能" />
      </label>

      <div class="community-filter-row">
        <label>
          <span>来源</span>
          <select v-model="sourceFilter">
            <option value="all">全部来源</option>
            <option value="generated">系统生成</option>
            <option value="uploaded">用户上传</option>
          </select>
        </label>

        <label>
          <span>模板</span>
          <select v-model="templateFilter">
            <option value="all">全部模板</option>
            <option v-for="template in templateOptions" :key="template" :value="template">{{ template }}</option>
          </select>
        </label>

        <label>
          <span>排序</span>
          <select v-model="sortMode">
            <option value="latest">最近更新</option>
            <option value="hot">互动热度</option>
            <option value="score">评分优先</option>
            <option value="comments">评论最多</option>
            <option value="likes">点赞最多</option>
          </select>
        </label>

        <button v-if="hasActiveFilters" class="outline-button compact" type="button" @click="resetFilters">
          <Icon name="close" :size="16" />清空
        </button>
      </div>
    </section>

    <section class="community-feed">
      <div class="community-feed-head">
        <h2><Icon name="group" :size="22" />公开简历</h2>
        <span class="community-result-note">{{ resultNote }}</span>
      </div>

      <p v-if="notice" class="community-error-message">{{ notice }}</p>

      <div v-if="loading" class="community-inline-loading" role="status" aria-live="polite">
        <span class="loading-spinner" aria-hidden="true"></span>
        <span>正在加载社区简历</span>
      </div>

      <p v-else-if="!resumes.length && !notice" class="community-empty-line">
        暂无公开简历。
      </p>

      <p v-else-if="!filteredResumes.length" class="community-empty-line">
        没有符合当前筛选条件的简历。
      </p>

      <div v-else class="community-post-grid">
        <article
          v-for="resume in filteredResumes"
          :key="resume.id"
          class="community-post-card"
          role="link"
          tabindex="0"
          :aria-label="`进入 ${resume.name || '未命名简历'} 的详情与评论`"
          @click="openResume(resume.id)"
          @keydown.enter.self.prevent="openResume(resume.id)"
          @keydown.space.self.prevent="openResume(resume.id)"
        >
          <div class="community-thumb-wrap">
            <ResumeMiniature class="community-post-thumb" :item="resume" wide />
            <span class="source-badge">{{ sourceLabel(resume) }}</span>
          </div>

          <div class="community-post-main">
            <div class="community-post-meta">
              <div class="community-author">
                <div class="community-author-avatar" aria-hidden="true">
                  <img
                    v-if="avatarUrlOf(resume) && !avatarFailed(resume.ownerId)"
                    :src="avatarUrlOf(resume)"
                    :alt="`${resume.ownerName || '匿名用户'}的头像`"
                    loading="lazy"
                    @error="markAvatarFailed(resume.ownerId)"
                  />
                  <span v-else>{{ avatarInitialOf(resume.ownerName) }}</span>
                </div>
                <div class="community-author-copy">
                  <strong class="community-owner">{{ resume.ownerName || '匿名用户' }}</strong>
                  <span>公开简历</span>
                </div>
              </div>
              <time>{{ resume.updatedAt || resume.createdAt || '刚刚更新' }}</time>
            </div>

            <h2>{{ resume.name || '未命名简历' }}</h2>
            <p class="community-post-subtitle">
              {{ resume.position || resume.resume?.title || '未填写岗位' }} · {{ resume.templateTitle || '默认模板' }}
            </p>
            <p class="community-summary">{{ summaryOf(resume) }}</p>

            <div v-if="skillPreview(resume).length" class="chip-row compact-chip-row">
              <span v-for="skill in skillPreview(resume)" :key="skill" class="gray-chip">{{ skill }}</span>
            </div>

            <div class="community-card-actions">
              <button
                type="button"
                title="点赞"
                :aria-label="`${resume.liked ? '取消点赞' : '点赞'} ${resume.name || '简历'}`"
                :class="{ active: resume.liked }"
                :disabled="busyAction === `like-${resume.id}`"
                @click.stop="toggleLike(resume)"
              >
                <Icon name="heart" :size="18" />{{ resume.likeCount }}
              </button>
              <button
                type="button"
                title="收藏"
                :aria-label="`${resume.favorited ? '取消收藏' : '收藏'} ${resume.name || '简历'}`"
                :class="{ active: resume.favorited }"
                :disabled="busyAction === `favorite-${resume.id}`"
                @click.stop="toggleFavorite(resume)"
              >
                <Icon name="bookmark" :size="18" />{{ resume.favoriteCount }}
              </button>
              <span title="评论数"><Icon name="comment" :size="18" />{{ resume.commentCount }}</span>
              <span v-if="scoreOf(resume)" title="评分"><Icon name="star" :size="17" />{{ scoreOf(resume) }}分</span>
            </div>
          </div>
        </article>
      </div>
    </section>
  </section>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { api } from '../api'
import Icon from '../components/Icon.vue'
import ResumeMiniature from '../components/ResumeMiniature.vue'

const router = useRouter()
const resumes = ref([])
const loading = ref(false)
const busyAction = ref('')
const notice = ref('')
const searchText = ref('')
const sourceFilter = ref('all')
const templateFilter = ref('all')
const sortMode = ref('latest')
const failedAvatarIds = ref(new Set())

const templateOptions = computed(() => {
  const values = resumes.value
    .map((resume) => resume.templateTitle || '默认模板')
    .filter(Boolean)
  return Array.from(new Set(values)).sort((a, b) => a.localeCompare(b, 'zh-CN'))
})

const hasActiveFilters = computed(() => {
  return Boolean(searchText.value) || sourceFilter.value !== 'all' || templateFilter.value !== 'all' || sortMode.value !== 'latest'
})

const filteredResumes = computed(() => {
  const keyword = normalize(searchText.value)
  const filtered = resumes.value.filter((resume) => {
    if (sourceFilter.value !== 'all' && sourceOf(resume) !== sourceFilter.value) return false
    if (templateFilter.value !== 'all' && (resume.templateTitle || '默认模板') !== templateFilter.value) return false
    if (!keyword) return true
    return filterTextOf(resume).includes(keyword)
  })

  return [...filtered].sort((a, b) => {
    if (sortMode.value === 'hot') return hotScoreOf(b) - hotScoreOf(a)
    if (sortMode.value === 'score') return scoreOf(b) - scoreOf(a)
    if (sortMode.value === 'comments') return numberOf(b.commentCount) - numberOf(a.commentCount)
    if (sortMode.value === 'likes') return numberOf(b.likeCount) - numberOf(a.likeCount)
    return timestampOf(b) - timestampOf(a)
  })
})

const resultNote = computed(() => {
  if (loading.value) return '加载中'
  if (!resumes.value.length) return '暂无数据'
  return hasActiveFilters.value ? `已筛选 ${filteredResumes.value.length} 份` : '按最近更新排序'
})

const loadResumes = async () => {
  loading.value = true
  notice.value = ''
  try {
    resumes.value = await api.getCommunityResumes()
  } catch (error) {
    console.warn('Failed to load community resumes', error)
    resumes.value = []
    notice.value = `社区简历加载失败：${error.message || '请确认后端服务已启动最新版本。'}`
  } finally {
    loading.value = false
  }
}

const openResume = (id) => {
  if (!id) return
  router.push(`/community/${encodeURIComponent(id)}`)
}

const resetFilters = () => {
  searchText.value = ''
  sourceFilter.value = 'all'
  templateFilter.value = 'all'
  sortMode.value = 'latest'
}

const toggleLike = async (resume) => {
  await toggleReaction(resume, 'like')
}

const toggleFavorite = async (resume) => {
  await toggleReaction(resume, 'favorite')
}

const toggleReaction = async (resume, type) => {
  if (!resume?.id || busyAction.value) return
  busyAction.value = `${type}-${resume.id}`
  notice.value = ''
  try {
    const updated = type === 'like'
      ? await api.toggleCommunityLike(resume.id)
      : await api.toggleCommunityFavorite(resume.id)
    updateResumeInList(updated)
  } catch (error) {
    console.warn('Failed to update community reaction', error)
    notice.value = '互动更新失败，请稍后重试。'
  } finally {
    busyAction.value = ''
  }
}

const updateResumeInList = (updated) => {
  resumes.value = resumes.value.map((item) => (item.id === updated.id ? { ...item, ...updated, comments: item.comments } : item))
}

const summaryOf = (resume) => {
  const summary = cleanSummary(resume?.resume?.summary) || cleanSummary(resume?.review?.headline)
  return summary || (sourceOf(resume) === 'uploaded' ? '用户上传的原始简历，可进入详情查看互动。' : '这份简历暂未填写摘要。')
}

const cleanSummary = (value) => {
  const text = String(value || '').trim()
  if (!text || isInternalFailureText(text)) return ''
  return text
}

const isInternalFailureText = (text) => /AI调用失败|ConnectException|Exception|HTTP|OPENAI|本地规则评分|本地规则诊断|调用失败/i.test(text)

const skillPreview = (resume, limit = 5) => {
  const skills = Array.isArray(resume?.resume?.skills) ? resume.resume.skills : []
  return skills.slice(0, limit)
}

const sourceOf = (resume) => (resume?.sourceType === 'uploaded' || !resume?.resume ? 'uploaded' : 'generated')

const sourceLabel = (resume) => (sourceOf(resume) === 'uploaded' ? '用户上传' : '系统生成')

const avatarUrlOf = (resume) => resume?.ownerId ? api.publicUserAvatarUrl(resume.ownerId) : ''

const avatarFailed = (userId) => Boolean(userId && failedAvatarIds.value.has(userId))

const markAvatarFailed = (userId) => {
  if (!userId || failedAvatarIds.value.has(userId)) return
  failedAvatarIds.value = new Set([...failedAvatarIds.value, userId])
}

const avatarInitialOf = (value) => {
  const text = String(value || '匿').trim()
  return text.slice(0, 1).toUpperCase()
}

const scoreOf = (resume) => numberOf(resume?.review?.score)

const hotScoreOf = (resume) => {
  return numberOf(resume?.likeCount) * 3
    + numberOf(resume?.favoriteCount) * 2
    + numberOf(resume?.commentCount) * 4
    + scoreOf(resume)
}

const timestampOf = (resume) => {
  const value = resume?.updatedAt || resume?.createdAt || ''
  const time = new Date(String(value).replace(' ', 'T')).getTime()
  return Number.isFinite(time) ? time : 0
}

const filterTextOf = (resume) => {
  const skills = Array.isArray(resume?.resume?.skills) ? resume.resume.skills.join(' ') : ''
  return normalize([
    resume?.name,
    resume?.ownerName,
    resume?.position,
    resume?.templateTitle,
    resume?.fileName,
    resume?.resume?.title,
    cleanSummary(resume?.resume?.summary),
    cleanSummary(resume?.review?.headline),
    skills,
  ].filter(Boolean).join(' '))
}

const normalize = (value) => String(value || '').trim().toLowerCase()

const numberOf = (value) => {
  const number = Number(value)
  return Number.isFinite(number) ? number : 0
}

onMounted(loadResumes)
</script>

<style scoped>
.community-page {
  width: min(100%, 1240px);
}

.community-heading {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 24px;
  margin-bottom: 24px;
}

.community-toolbar {
  display: grid;
  grid-template-columns: minmax(280px, 1fr) minmax(0, auto);
  gap: 16px;
  align-items: center;
  margin-bottom: 28px;
  padding: 18px;
}

.community-search-field {
  display: flex;
  align-items: center;
  gap: 10px;
  min-height: 48px;
  padding: 0 16px;
  color: #64748b;
  background: #f8fafc;
  border: 1px solid #d8dee9;
  border-radius: 8px;
}

.community-search-field input {
  flex: 1;
  width: auto;
  height: auto;
  min-width: 0;
  padding: 0;
  background: transparent;
  border: 0;
  box-shadow: none;
}

.community-search-field input:focus {
  box-shadow: none;
}

.community-filter-row {
  display: flex;
  align-items: center;
  justify-content: flex-end;
  gap: 12px;
  flex-wrap: wrap;
}

.community-filter-row label {
  display: flex;
  align-items: center;
  gap: 8px;
  color: #64748b;
  font-size: 13px;
  font-weight: 900;
}

.community-filter-row select {
  width: auto;
  min-width: 118px;
  height: 42px;
  padding: 0 34px 0 12px;
  background-color: #fff;
}

.community-feed {
  min-width: 0;
}

.community-feed-head,
.community-post-meta,
.community-card-actions {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.community-feed-head {
  margin-bottom: 18px;
}

.community-feed-head h2 {
  display: flex;
  align-items: center;
  gap: 10px;
  margin: 0;
}

.community-result-note {
  color: #64748b;
  font-size: 14px;
  font-weight: 800;
}

.community-post-grid {
  display: grid;
  gap: 18px;
}

.community-post-card {
  display: grid;
  grid-template-columns: minmax(190px, 240px) minmax(0, 1fr);
  min-width: 0;
  overflow: hidden;
  text-align: left;
  background: rgba(255, 255, 255, 0.94);
  border: 1px solid #d8dee9;
  border-radius: 8px;
  box-shadow: var(--shadow);
  cursor: pointer;
  transition: transform 0.2s ease, border-color 0.2s ease, box-shadow 0.2s ease;
}

.community-post-card:hover,
.community-post-card:focus-visible {
  border-color: #7aa8ff;
  box-shadow: 0 18px 42px rgba(0, 102, 255, 0.12);
  outline: none;
  transform: translateY(-3px);
}

.community-thumb-wrap {
  position: relative;
  display: flex;
  align-items: flex-start;
  padding: 18px;
  background: linear-gradient(180deg, #f8fbff 0%, #ffffff 100%);
}

.community-post-thumb {
  width: 100%;
}

.source-badge {
  position: absolute;
  top: 28px;
  left: 28px;
  padding: 6px 10px;
  color: #0758d8;
  background: rgba(239, 246, 255, 0.92);
  border: 1px solid #bfdbfe;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 900;
}

.community-post-main {
  display: flex;
  flex: 1;
  flex-direction: column;
  min-width: 0;
  padding: 22px 24px 20px;
}

.community-post-meta {
  color: #94a3b8;
  font-size: 13px;
  font-weight: 800;
}

.community-author {
  display: flex;
  align-items: center;
  min-width: 0;
  gap: 10px;
}

.community-author-avatar {
  display: grid;
  flex: 0 0 38px;
  place-items: center;
  width: 38px;
  height: 38px;
  overflow: hidden;
  color: #0758d8;
  background: #e8f1ff;
  border: 1px solid #c7dcff;
  border-radius: 50%;
  font-size: 16px;
  font-weight: 900;
}

.community-author-avatar img {
  display: block;
  width: 100%;
  height: 100%;
  object-fit: cover;
}

.community-author-copy {
  display: grid;
  min-width: 0;
  gap: 2px;
}

.community-author-copy span {
  color: #94a3b8;
  font-size: 12px;
  font-weight: 700;
}

.community-post-meta time {
  flex: 0 0 auto;
  white-space: nowrap;
}

.community-owner {
  color: #0758d8;
}

.community-post-card h2 {
  display: -webkit-box;
  min-height: 0;
  margin: 18px 0 8px;
  overflow: hidden;
  color: #111827;
  font-size: 24px;
  line-height: 1.28;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}

.community-post-subtitle,
.community-summary,
.community-empty-line {
  margin: 0;
  color: #64748b;
  line-height: 1.7;
}

.community-post-subtitle {
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.community-summary {
  display: -webkit-box;
  min-height: 54px;
  margin-top: 12px;
  overflow: hidden;
  -webkit-line-clamp: 2;
  -webkit-box-orient: vertical;
}

.compact-chip-row {
  gap: 8px;
  min-height: 31px;
  margin-top: 14px;
}

.compact-chip-row .gray-chip {
  padding: 6px 10px;
  font-size: 13px;
}

.community-card-actions {
  justify-content: flex-start;
  flex-wrap: wrap;
  margin-top: auto;
  padding-top: 18px;
  border-top: 1px solid #eef2f7;
}

.community-card-actions button,
.community-card-actions span {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  min-height: 36px;
  padding: 0 12px;
  color: #475569;
  background: #f8fafc;
  border: 1px solid #d8dee9;
  border-radius: 999px;
  font-weight: 800;
}

.community-card-actions button.active {
  color: #0758d8;
  background: #eff6ff;
  border-color: #b7c9ff;
}

.community-inline-loading {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  min-height: 120px;
  color: #64748b;
  font-weight: 800;
}

.community-error-message {
  margin: 0 0 18px;
  padding: 14px 16px;
  color: #9f1239;
  background: #fff1f2;
  border: 1px solid #fecdd3;
  border-radius: 8px;
  font-weight: 800;
  line-height: 1.6;
}

.community-empty-line {
  padding: 20px 0;
  font-weight: 800;
}

@media (max-width: 980px) {
  .community-heading,
  .community-toolbar {
    grid-template-columns: 1fr;
  }

  .community-heading {
    flex-direction: column;
  }

  .community-filter-row {
    justify-content: flex-start;
  }
}

@media (max-width: 640px) {
  .community-post-grid {
    grid-template-columns: 1fr;
  }

  .community-post-card {
    display: flex;
    flex-direction: column;
  }

  .community-thumb-wrap {
    padding-bottom: 0;
  }

  .community-filter-row label,
  .community-filter-row select,
  .community-filter-row button {
    width: 100%;
  }

  .community-filter-row label {
    align-items: flex-start;
    flex-direction: column;
  }
}
</style>
