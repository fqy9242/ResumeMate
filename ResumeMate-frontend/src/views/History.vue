<template>
  <section class="page-container history-page">
    <div class="history-head">
      <div class="page-heading compact-heading">
        <h1>历史记录</h1>
        <p>管理您过去生成的所有简历版本和岗位匹配分析报告。</p>
      </div>
      <div class="history-search">
        <Icon name="search" :size="24" />
        <input placeholder="搜索简历名称或目标岗位..." />
        <button><Icon name="filter" :size="18" />筛选</button>
      </div>
    </div>
    <div class="history-table-head">
      <span>简历名称</span>
      <span>目标岗位</span>
      <span>匹配分数</span>
      <span>状态 & 时间</span>
      <span>操作</span>
    </div>
    <div class="history-list">
      <article v-for="record in historyRecords" :key="record.name" class="history-row" :class="`tone-${record.tone}`">
        <div class="history-name">
          <span class="record-icon"><Icon :name="record.icon" :size="26" /></span>
          <div>
            <strong>{{ record.name }}</strong>
            <p>{{ record.version }}</p>
          </div>
        </div>
        <div class="history-target"><span><Icon name="work" :size="18" /></span>{{ record.target }}</div>
        <div><span class="score-pill" :class="{ low: record.score < 60 }">{{ record.score }}%</span></div>
        <div class="history-status">
          <span class="status-pill">{{ record.status }}</span>
          <p>{{ record.time }}</p>
        </div>
        <div class="row-actions">
          <button><Icon name="eye" :size="20" /></button>
          <button><Icon name="sync" :size="20" /></button>
          <button><Icon name="download" :size="20" /></button>
          <button><Icon name="trash" :size="20" /></button>
        </div>
      </article>
    </div>
    <div class="pagination">
      <button><Icon name="back" :size="18" /></button>
      <button class="active">1</button>
      <button>2</button>
      <button>3</button>
      <span>...</span>
      <button><Icon name="back" :size="18" /></button>
    </div>
  </section>
</template>
<script setup>
import Icon from '../components/Icon.vue'
import { historyRecords } from '../data'
</script>
