<template>
  <section class="page-container community-detail-page">
    <button class="outline-button compact back-button" type="button" @click="backToCommunity">
      <Icon name="back" :size="18" />返回社区
    </button>

    <div v-if="loading" class="community-inline-loading" role="status" aria-live="polite">
      <span class="loading-spinner" aria-hidden="true"></span>
      <span>正在读取简历详情</span>
    </div>

    <div v-else-if="errorMessage" class="glass-card community-error-block">
      <h2>无法查看该简历</h2>
      <p>{{ errorMessage }}</p>
    </div>

    <div v-else-if="selected" class="community-detail-layout">
      <article class="glass-card community-post-detail">
        <header class="community-detail-head">
          <div class="community-detail-heading">
            <div class="community-detail-author">
              <div class="community-author-avatar" aria-hidden="true">
                <img
                  v-if="avatarUrl && !avatarFailed"
                  :src="avatarUrl"
                  :alt="`${selected.ownerName || '匿名用户'}的头像`"
                  @error="avatarFailed = true"
                />
                <span v-else>{{ avatarInitialOf(selected.ownerName) }}</span>
              </div>
              <div>
                <span class="community-owner">{{ selected.ownerName || '匿名用户' }}</span>
                <span class="community-detail-author-label">公开简历 · {{ selected.updatedAt || selected.createdAt || '刚刚更新' }}</span>
              </div>
            </div>
            <h1>{{ selected.name || '未命名简历' }}</h1>
            <p>{{ selected.position || selected.resume?.title || '未填写岗位' }} · {{ selected.templateTitle || '默认模板' }}</p>
          </div>
          <a class="outline-button compact" :href="`/share/resumes/${selected.id}`" target="_blank" rel="noreferrer">
            <Icon name="eye" :size="18" />查看原简历
          </a>
        </header>

        <div class="community-detail-actions">
          <button type="button" :class="{ active: selected.liked }" :disabled="busyAction === `like-${selected.id}`" @click="toggleLike">
            <Icon name="heart" :size="18" />{{ selected.liked ? '已点赞' : '点赞' }} · {{ selected.likeCount }}
          </button>
          <button type="button" :class="{ active: selected.favorited }" :disabled="busyAction === `favorite-${selected.id}`" @click="toggleFavorite">
            <Icon name="bookmark" :size="18" />{{ selected.favorited ? '已收藏' : '收藏' }} · {{ selected.favoriteCount }}
          </button>
          <span><Icon name="comment" :size="18" />{{ selected.commentCount }} 条评论</span>
        </div>

        <section class="community-resume-summary">
          <h2>简历摘要</h2>
          <p>{{ summaryOf(selected) }}</p>
          <div v-if="skillPreview(selected, 10).length" class="chip-row compact-chip-row">
            <span v-for="skill in skillPreview(selected, 10)" :key="skill" class="gray-chip">{{ skill }}</span>
          </div>
        </section>

        <section class="community-comments">
          <div class="community-section-title">
            <h2>评论</h2>
            <span>{{ selected.commentCount }} 条</span>
          </div>

          <form class="comment-form" @submit.prevent="submitComment">
            <textarea v-model="commentText" maxlength="1000" placeholder="写下你的看法或建议"></textarea>
            <div class="comment-form-actions">
              <p v-if="notice" class="save-feedback left">{{ notice }}</p>
              <button class="primary-button compact" type="submit" :disabled="commentBusy || !commentText.trim()">
                <Icon name="send" :size="18" />{{ commentBusy ? '发送中...' : '发表评论' }}
              </button>
            </div>
          </form>

          <div v-if="selected.comments?.length" class="comment-list">
            <article v-for="comment in selected.comments" :key="comment.id" class="comment-item">
              <div class="comment-meta">
                <strong>{{ comment.username || '匿名用户' }}</strong>
                <span>{{ comment.createdAt }}</span>
              </div>
              <p>{{ comment.content }}</p>
            </article>
          </div>
          <p v-else class="muted-text">暂无评论。</p>
        </section>
      </article>

      <aside class="community-detail-side">
        <ResumeMiniature :item="selected" large />
      </aside>
    </div>
  </section>
</template>

<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { api } from '../api'
import Icon from '../components/Icon.vue'
import ResumeMiniature from '../components/ResumeMiniature.vue'

const route = useRoute()
const router = useRouter()
const selected = ref(null)
const loading = ref(false)
const busyAction = ref('')
const commentBusy = ref(false)
const commentText = ref('')
const notice = ref('')
const errorMessage = ref('')
const avatarFailed = ref(false)

const avatarUrl = computed(() => selected.value?.ownerId ? api.publicUserAvatarUrl(selected.value.ownerId) : '')

const loadDetail = async () => {
  const id = route.params.id
  if (!id) return
  loading.value = true
  notice.value = ''
  errorMessage.value = ''
  try {
    selected.value = await api.getCommunityResume(id)
    avatarFailed.value = false
  } catch (error) {
    console.warn('Failed to load community resume detail', error)
    selected.value = null
    errorMessage.value = '该简历未公开、已被删除，或后端服务暂时不可用。'
  } finally {
    loading.value = false
  }
}

const backToCommunity = () => {
  router.push('/community')
}

const toggleLike = async () => {
  await toggleReaction('like')
}

const toggleFavorite = async () => {
  await toggleReaction('favorite')
}

const toggleReaction = async (type) => {
  if (!selected.value?.id || busyAction.value) return
  busyAction.value = `${type}-${selected.value.id}`
  notice.value = ''
  try {
    selected.value = type === 'like'
      ? await api.toggleCommunityLike(selected.value.id)
      : await api.toggleCommunityFavorite(selected.value.id)
  } catch (error) {
    console.warn('Failed to update community reaction', error)
    notice.value = '互动更新失败，请稍后重试。'
  } finally {
    busyAction.value = ''
  }
}

const submitComment = async () => {
  if (!selected.value?.id || !commentText.value.trim() || commentBusy.value) return
  commentBusy.value = true
  notice.value = ''
  try {
    selected.value = await api.addCommunityComment(selected.value.id, {
      content: commentText.value.trim(),
    })
    commentText.value = ''
  } catch (error) {
    console.warn('Failed to add community comment', error)
    notice.value = '评论失败，请稍后重试。'
  } finally {
    commentBusy.value = false
  }
}

const summaryOf = (resume) => {
  const summary = cleanSummary(resume?.resume?.summary) || cleanSummary(resume?.review?.headline)
  return summary || (sourceOf(resume) === 'uploaded' ? '用户上传的原始简历，可在详情页查看摘要并互动。' : '这份简历暂未填写摘要。')
}

const cleanSummary = (value) => {
  const text = String(value || '').trim()
  if (!text || isInternalFailureText(text)) return ''
  return text
}

const isInternalFailureText = (text) => /AI调用失败|ConnectException|Exception|HTTP|OPENAI|本地规则评分|本地规则诊断|调用失败/i.test(text)

const sourceOf = (resume) => (resume?.sourceType === 'uploaded' || !resume?.resume ? 'uploaded' : 'generated')

const skillPreview = (resume, limit = 8) => {
  const skills = Array.isArray(resume?.resume?.skills) ? resume.resume.skills : []
  return skills.slice(0, limit)
}

const avatarInitialOf = (value) => {
  const text = String(value || '匿').trim()
  return text.slice(0, 1).toUpperCase()
}

watch(() => route.params.id, loadDetail)
onMounted(loadDetail)
</script>

<style scoped>
.community-detail-page {
  width: min(100%, 1180px);
}

.back-button {
  margin-bottom: 18px;
}

.community-detail-layout {
  display: grid;
  grid-template-columns: minmax(0, 1fr) 300px;
  gap: 28px;
  align-items: start;
}

.community-post-detail {
  min-width: 0;
  padding: 28px;
}

.community-detail-head,
.community-section-title,
.comment-form-actions,
.comment-meta {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
}

.community-detail-head {
  align-items: flex-start;
  padding-bottom: 22px;
  border-bottom: 1px solid #d8dee9;
}

.community-detail-heading {
  min-width: 0;
}

.community-detail-author {
  display: flex;
  align-items: center;
  gap: 11px;
}

.community-detail-author .community-author-avatar {
  width: 44px;
  height: 44px;
  flex-basis: 44px;
}

.community-detail-author-label {
  display: block;
  margin-top: 3px;
  color: #94a3b8;
  font-size: 12px;
  font-weight: 700;
}

.community-owner {
  color: #0758d8;
  font-size: 13px;
  font-weight: 900;
}

.community-detail-head h1 {
  margin: 18px 0 8px;
  color: #111827;
  font-size: 36px;
  line-height: 1.2;
}

.community-detail-head p,
.community-resume-summary p,
.comment-item p,
.muted-text {
  margin: 0;
  color: #64748b;
  line-height: 1.75;
}

.community-detail-actions {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 20px;
}

.community-detail-actions button,
.community-detail-actions span {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  min-height: 38px;
  padding: 0 13px;
  color: #475569;
  background: #f8fafc;
  border: 1px solid #d8dee9;
  border-radius: 999px;
  font-weight: 800;
}

.community-detail-actions button.active {
  color: #0758d8;
  background: #eff6ff;
  border-color: #b7c9ff;
}

.community-resume-summary,
.community-comments {
  margin-top: 28px;
  padding-top: 26px;
  border-top: 1px solid #e5e7eb;
}

.community-resume-summary h2,
.community-section-title h2 {
  margin: 0 0 14px;
  color: #111827;
  font-size: 22px;
}

.community-section-title {
  margin-bottom: 16px;
}

.community-section-title span {
  color: #64748b;
  font-weight: 800;
}

.compact-chip-row {
  gap: 8px;
  margin-top: 14px;
}

.compact-chip-row .gray-chip {
  padding: 6px 10px;
  font-size: 13px;
}

.comment-form textarea {
  min-height: 128px;
  resize: vertical;
}

.comment-form-actions {
  margin-top: 12px;
  align-items: flex-start;
}

.comment-list {
  margin-top: 20px;
}

.comment-item {
  padding: 18px 0;
  border-top: 1px solid #eef2f7;
}

.comment-meta {
  margin-bottom: 8px;
}

.comment-meta strong {
  color: #111827;
}

.comment-meta span {
  color: #94a3b8;
  font-size: 13px;
}

.community-detail-side {
  position: sticky;
  top: 108px;
}

.community-inline-loading {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  min-height: 140px;
  color: #64748b;
  font-weight: 800;
}

.community-error-block {
  padding: 28px;
}

.community-error-block h2 {
  margin: 0 0 10px;
}

.community-error-block p {
  margin: 0;
  color: #64748b;
}

@media (max-width: 980px) {
  .community-detail-layout {
    grid-template-columns: 1fr;
  }

  .community-detail-side {
    order: -1;
    position: static;
  }
}

@media (max-width: 640px) {
  .community-post-detail {
    padding: 22px;
  }

  .community-detail-head,
  .comment-form-actions {
    align-items: flex-start;
    flex-direction: column;
  }

  .community-detail-head h1 {
    font-size: 30px;
  }
}
</style>
