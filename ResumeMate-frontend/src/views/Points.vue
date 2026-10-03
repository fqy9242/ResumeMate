<template>
  <section class="points-page">
    <header class="points-heading">
      <div>
        <span class="points-eyebrow">账户权益</span>
        <h1>积分中心</h1>
        <p>使用 AI 功能消耗积分，完成任务后自动到账。</p>
      </div>
      <button type="button" class="outline-button refresh-button" :disabled="loading" @click="loadSummary">
        <Icon name="sync" :size="17" />{{ loading ? '刷新中...' : '刷新数据' }}
      </button>
    </header>

    <p v-if="errorMessage" class="points-feedback error" role="alert">{{ errorMessage }}</p>

    <section v-if="summary" class="points-overview" aria-label="积分概览">
      <article class="point-balance-card">
        <div class="balance-head">
          <span class="balance-icon"><Icon name="medal" :size="22" /></span>
          <span>当前可用积分</span>
        </div>
        <div>
          <strong>{{ summary.account?.balance ?? 0 }}</strong>
        </div>
        <span class="balance-note">可用于 AI 分析、优化和生成</span>
      </article>
      <article class="point-stat-card">
        <span class="stat-label">累计获得</span>
        <strong>+{{ summary.account?.totalEarned ?? 0 }}</strong>
        <small>任务与活动奖励</small>
      </article>
      <article class="point-stat-card">
        <span class="stat-label">累计消耗</span>
        <strong>-{{ summary.account?.totalSpent ?? 0 }}</strong>
        <small>AI 功能调用记录</small>
      </article>
    </section>

    <div v-if="summary" class="points-content-grid">
      <section class="points-panel task-panel">
        <div class="panel-heading">
          <div>
            <h2>获取积分</h2>
            <p>完成下面的任务，奖励会自动发放到账户。</p>
          </div>
          <span class="panel-count">{{ completedTaskCount }}/{{ (summary.tasks || []).length }} 已完成</span>
        </div>
        <div class="task-list">
          <article v-for="task in summary.tasks || []" :key="task.code" class="point-task" :class="{ completed: task.completed }">
            <span class="task-icon"><Icon :name="task.completed ? 'check' : taskIcon(task.code)" :size="19" /></span>
            <div class="task-copy">
              <strong>{{ task.title }}</strong>
              <p>{{ task.description }}</p>
            </div>
            <span class="task-reward">+{{ task.rewardPoints }}</span>
            <button v-if="!task.completed && task.code !== 'DAILY_LOGIN'" type="button" class="task-action" @click="goToTask(task.code)">
              去完成
            </button>
            <span v-else class="task-status">{{ task.code === 'DAILY_LOGIN' ? '今日已领取' : '已完成' }}</span>
          </article>
        </div>
        <section v-if="(summary.rules || []).length" class="community-rules" aria-label="社区积分规则">
          <div class="rules-heading">
            <div>
              <h3>社区奖励</h3>
              <p>公开简历获得真实互动后，积分自动发放。</p>
            </div>
            <span>每日最多 {{ communityDailyLimit }} 分</span>
          </div>
          <div class="rules-list">
            <div v-for="rule in summary.rules" :key="rule.code" class="rule-row">
              <span class="rule-mark"><Icon name="group" :size="15" /></span>
              <span class="rule-title">{{ rule.title }}</span>
              <span class="rule-description">{{ rule.description }}</span>
              <strong>+{{ rule.rewardPoints }}</strong>
            </div>
          </div>
        </section>
      </section>

      <section class="points-panel ledger-panel">
        <div class="panel-heading">
          <div>
            <h2>积分流水</h2>
            <p>最近 20 笔积分变化。</p>
          </div>
          <span class="panel-count">最近记录</span>
        </div>
        <div v-if="!(summary.transactions || []).length" class="ledger-empty">暂无积分流水</div>
        <div v-else class="ledger-list">
          <article v-for="item in summary.transactions" :key="item.id" class="ledger-row">
            <span class="ledger-icon" :class="item.amount >= 0 ? 'earn' : 'spend'">
              <Icon :name="item.amount >= 0 ? 'plus' : 'minus'" :size="16" />
            </span>
            <div class="ledger-copy">
              <strong>{{ item.description }}</strong>
              <small>{{ item.createdAt }}</small>
            </div>
            <span class="ledger-amount" :class="item.amount >= 0 ? 'earn' : 'spend'">
              {{ item.amount >= 0 ? '+' : '' }}{{ item.amount }}
            </span>
            <small class="ledger-balance">余额 {{ item.balanceAfter }}</small>
          </article>
        </div>
      </section>
    </div>

    <div v-else-if="loading" class="points-loading">正在加载积分信息...</div>
  </section>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import Icon from '../components/Icon.vue'
import { api } from '../api'

const router = useRouter()
const summary = ref(null)
const loading = ref(false)
const errorMessage = ref('')

const completedTaskCount = computed(() => (summary.value?.tasks || []).filter((task) => task.completed).length)
const communityDailyLimit = computed(() => Math.max(...(summary.value?.rules || []).map((rule) => rule.dailyLimit || 0), 0))

const taskRoutes = {
  PROFILE_COMPLETE: '/personal',
  UPLOAD_RESUME: '/resumes',
  PUBLIC_RESUME: '/resumes',
  GENERATE_RESUME: '/generate',
}

const taskIcon = (code) => ({
  PROFILE_COMPLETE: 'user',
  UPLOAD_RESUME: 'upload',
  PUBLIC_RESUME: 'group',
  GENERATE_RESUME: 'sparkle',
  DAILY_LOGIN: 'calendar',
}[code] || 'check')

const goToTask = (code) => {
  const route = taskRoutes[code]
  if (route) router.push(route)
}

const loadSummary = async () => {
  loading.value = true
  errorMessage.value = ''
  try {
    summary.value = await api.getPointSummary()
  } catch (error) {
    errorMessage.value = error.message || '积分信息加载失败，请稍后重试。'
  } finally {
    loading.value = false
  }
}

onMounted(loadSummary)
</script>

<style scoped>
.points-heading {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 24px;
}

.refresh-button {
  flex: 0 0 auto;
  display: inline-flex;
  align-items: center;
  gap: 8px;
  min-height: 42px;
  padding: 0 16px;
}

.points-feedback {
  margin: -18px 0 24px;
  color: #b45309;
  font-size: 14px;
}

.points-feedback.error {
  color: #b42318;
}

.points-overview {
  display: grid;
  grid-template-columns: 1.6fr 1fr 1fr;
  gap: 18px;
}

.point-balance-card,
.point-stat-card,
.points-panel {
  border: 1px solid #dfe6f0;
  background: rgba(255, 255, 255, 0.94);
  box-shadow: var(--shadow);
}

.point-balance-card,
.point-stat-card {
  min-height: 132px;
  border-radius: 14px;
  padding: 24px;
}

.point-balance-card {
  display: flex;
  align-items: center;
  gap: 16px;
  color: #fff;
  border-color: #0758d8;
  background: linear-gradient(135deg, #0758d8, #0066ff 62%, #00788a);
}

.balance-icon {
  width: 52px;
  height: 52px;
  display: grid;
  place-items: center;
  flex: 0 0 auto;
  border-radius: 14px;
  background: rgba(255, 255, 255, 0.2);
}

.point-balance-card p,
.point-stat-card p,
.point-stat-card small,
.balance-note {
  margin: 0;
}

.point-balance-card p,
.point-stat-card .stat-label {
  display: block;
  font-size: 15px;
}

.point-balance-card strong {
  display: block;
  margin-top: 5px;
  font-size: 42px;
  line-height: 1;
}

.balance-note {
  align-self: flex-start;
  margin-left: auto;
  padding-top: 4px;
  color: rgba(255, 255, 255, 0.82);
  font-size: 13px;
  white-space: nowrap;
}

.point-stat-card {
  display: flex;
  flex-direction: column;
  justify-content: center;
}

.point-stat-card .stat-label {
  color: #53647c;
}

.point-stat-card strong {
  margin: 10px 0 4px;
  color: #101828;
  font-size: 34px;
  line-height: 1;
}

.point-stat-card small {
  color: #8a99ae;
  font-size: 13px;
}

.points-content-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.1fr) minmax(380px, 0.9fr);
  gap: 22px;
  margin-top: 22px;
}

.points-panel {
  min-width: 0;
  border-radius: 14px;
  padding: 24px;
}

.panel-heading {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 16px;
  padding-bottom: 16px;
  border-bottom: 1px solid #e7ecf3;
}

.panel-heading > .svg-icon {
  color: #0b67dc;
}

.panel-heading h2 {
  margin: 0 0 5px;
  color: #172033;
  font-size: 22px;
}

.panel-heading p {
  margin: 0;
  color: #75849a;
  font-size: 14px;
}

.task-list,
.ledger-list {
  display: grid;
}

.point-task {
  min-width: 0;
  display: grid;
  grid-template-columns: 38px minmax(0, 1fr) auto auto;
  align-items: center;
  gap: 12px;
  padding: 16px 0;
  border-bottom: 1px solid #edf1f6;
}

.point-task:last-child,
.ledger-row:last-child {
  border-bottom: 0;
}

.task-icon,
.ledger-icon {
  width: 36px;
  height: 36px;
  display: grid;
  place-items: center;
  border-radius: 10px;
  color: #0965d5;
  background: #e8f1ff;
}

.point-task.completed .task-icon {
  color: #087443;
  background: #e3f7ed;
}

.task-copy {
  min-width: 0;
}

.task-copy strong,
.task-copy p {
  display: block;
  overflow: hidden;
  text-overflow: ellipsis;
}

.task-copy strong {
  color: #24324a;
  font-size: 15px;
}

.task-copy p {
  margin: 4px 0 0;
  color: #8391a5;
  font-size: 13px;
  white-space: nowrap;
}

.task-reward {
  color: #0a67d8;
  font-size: 15px;
  font-weight: 700;
  white-space: nowrap;
}

.task-action,
.task-status {
  min-width: 68px;
  padding: 7px 10px;
  border-radius: 7px;
  text-align: center;
  font-size: 13px;
  white-space: nowrap;
}

.task-action {
  color: #0758d8;
  border: 1px solid #9fc2ff;
  background: #fff;
}

.task-action:hover {
  background: #eef5ff;
}

.task-status {
  color: #6b7d93;
  background: #f4f6f8;
}

.ledger-row {
  min-width: 0;
  display: grid;
  grid-template-columns: 32px minmax(0, 1fr) auto auto;
  align-items: center;
  gap: 10px;
  padding: 14px 0;
  border-bottom: 1px solid #edf1f6;
}

.ledger-icon {
  width: 30px;
  height: 30px;
}

.ledger-icon.earn,
.ledger-amount.earn {
  color: #087443;
}

.ledger-icon.spend,
.ledger-amount.spend {
  color: #b54708;
}

.ledger-icon.earn {
  background: #e3f7ed;
}

.ledger-icon.spend {
  background: #fff0e7;
}

.ledger-copy {
  min-width: 0;
}

.ledger-copy strong,
.ledger-copy small,
.ledger-balance {
  display: block;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.ledger-copy strong {
  color: #24324a;
  font-size: 14px;
}

.ledger-copy small,
.ledger-balance {
  margin-top: 4px;
  color: #8a99ae;
  font-size: 12px;
}

.ledger-amount {
  font-size: 15px;
  font-weight: 700;
  white-space: nowrap;
}

.ledger-balance {
  min-width: 62px;
  text-align: right;
}

.ledger-empty,
.points-loading {
  padding: 56px 20px;
  color: #7b8aa1;
  text-align: center;
}

/* Keep the points area dense and neutral when it is rendered inside Personal. */
.points-page {
  margin-top: 4px;
}

.points-heading {
  margin-bottom: 22px;
}

.points-eyebrow {
  display: block;
  margin-bottom: 8px;
  color: #1769d1;
  font-size: 13px;
  font-weight: 700;
  letter-spacing: 0.04em;
}

.points-heading h1 {
  margin: 0 0 7px;
  color: #172033;
  font-size: 30px;
  line-height: 1.2;
  font-weight: 750;
  letter-spacing: -0.02em;
}

.points-heading p {
  margin: 0;
  color: #738198;
  font-size: 15px;
}

.refresh-button {
  color: #1b5fbe;
  border-color: #bfd2eb;
  background: #fff;
  box-shadow: none;
}

.refresh-button:hover {
  border-color: #75a7e8;
  background: #f6f9fd;
}

.points-overview {
  grid-template-columns: 1.45fr 1fr 1fr;
  gap: 12px;
}

.point-balance-card,
.point-stat-card,
.points-panel {
  border-radius: 10px;
  box-shadow: 0 1px 3px rgba(23, 32, 51, 0.04);
}

.point-balance-card {
  min-height: 126px;
  display: block;
  padding: 20px 22px;
  color: #172033;
  border-color: #9fc4ef;
  background: #f7fbff;
}

.balance-head {
  display: flex;
  align-items: center;
  gap: 9px;
  color: #536d8e;
  font-size: 14px;
  font-weight: 600;
}

.balance-icon {
  width: 34px;
  height: 34px;
  border-radius: 9px;
  color: #0864cf;
  background: #dbeaff;
}

.point-balance-card strong {
  margin-top: 13px;
  color: #0b57b7;
  font-size: 38px;
}

.balance-note {
  display: block;
  margin: 6px 0 0;
  padding: 0;
  color: #7b8ea8;
  font-size: 12px;
}

.point-stat-card {
  min-height: 126px;
  padding: 20px 22px;
  background: #fff;
}

.point-stat-card strong {
  margin: 12px 0 5px;
  font-size: 32px;
}

.point-stat-card:nth-child(2) strong {
  color: #087443;
}

.point-stat-card:nth-child(3) strong {
  color: #b54708;
}

.points-content-grid {
  grid-template-columns: minmax(0, 1.15fr) minmax(360px, 0.85fr);
  gap: 12px;
  margin-top: 14px;
}

.points-panel {
  padding: 20px 22px;
  background: #fff;
}

.panel-heading {
  align-items: center;
  padding-bottom: 14px;
}

.panel-heading h2 {
  margin-bottom: 4px;
  font-size: 18px;
  font-weight: 700;
}

.panel-heading p {
  font-size: 13px;
}

.panel-count {
  flex: 0 0 auto;
  color: #7b8ba1;
  font-size: 12px;
  white-space: nowrap;
}

.point-task,
.ledger-row {
  padding: 14px 0;
}

.task-icon,
.ledger-icon {
  border-radius: 8px;
}

.task-action,
.task-status {
  border-radius: 6px;
}

.task-action {
  border-color: #9fc2e9;
  background: #fff;
}

.community-rules {
  margin-top: 18px;
  padding-top: 18px;
  border-top: 1px solid #e7ecf3;
}

.rules-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 14px;
  margin-bottom: 8px;
}

.rules-heading h3 {
  margin: 0 0 3px;
  color: #25344c;
  font-size: 15px;
}

.rules-heading p,
.rules-heading > span {
  margin: 0;
  color: #8290a4;
  font-size: 12px;
}

.rules-heading > span {
  flex: 0 0 auto;
  color: #1769d1;
  white-space: nowrap;
}

.rules-list {
  display: grid;
}

.rule-row {
  display: grid;
  grid-template-columns: 26px 76px minmax(0, 1fr) auto;
  align-items: center;
  gap: 8px;
  min-height: 34px;
  border-bottom: 1px solid #f0f3f7;
}

.rule-row:last-child {
  border-bottom: 0;
}

.rule-mark {
  width: 24px;
  height: 24px;
  display: grid;
  place-items: center;
  border-radius: 6px;
  color: #1769d1;
  background: #edf5ff;
}

.rule-title {
  color: #465873;
  font-size: 13px;
  white-space: nowrap;
}

.rule-description {
  overflow: hidden;
  color: #8996a8;
  font-size: 12px;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.rule-row strong {
  color: #087443;
  font-size: 13px;
  white-space: nowrap;
}

@media (max-width: 1100px) {
  .points-overview,
  .points-content-grid {
    grid-template-columns: 1fr;
  }
}

@media (max-width: 640px) {
  .points-heading {
    display: block;
  }

  .refresh-button {
    margin-top: 16px;
  }

  .point-task {
    grid-template-columns: 38px minmax(0, 1fr) auto;
  }

  .task-action,
  .task-status {
    grid-column: 2 / -1;
    justify-self: start;
  }

  .ledger-row {
    grid-template-columns: 32px minmax(0, 1fr) auto;
  }

  .ledger-balance {
    display: none;
  }

  .rule-row {
    grid-template-columns: 26px minmax(0, 1fr) auto;
  }

  .rule-description {
    display: none;
  }
}
</style>
